package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.events.mixin.MobAccessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class Swarm {
    interface Context extends EventActions.Context {
        void swarm(
                EntityType<? extends Mob> type,
                int count,
                int extra,
                int blocks,
                int duration,
                @Nullable ResourceLocation leader);
    }

    static EntityType<? extends Mob> type(ResourceLocation id) {
        if (id.equals(EntityType.getKey(EntityType.VINDICATOR))) return EntityType.VINDICATOR;
        if (id.equals(EntityType.getKey(EntityType.ENDERMITE))) return EntityType.ENDERMITE;
        throw new IllegalArgumentException("Unsafe swarm mob " + id);
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var fields =
                new Fields(json, "mob", "count", "per_player", "blocks", "break_ticks", "leader");
        var type = type(fields.id("mob"));
        var leader = fields.optional("leader");
        int count = fields.number("count", 1, 128, 6);
        int extra = fields.number("per_player", 0, 128, 2);
        int blocks = fields.number("blocks", 0, 8, 2);
        int duration = fields.number("break_ticks", 60, 1200, 160);
        return () ->
                (context, resumed) -> {
                    if (!resumed)
                        ((Context) context).swarm(type, count, extra, blocks, duration, leader);
                };
    }

    /** How far above or below a home its attackers may appear. */
    static final int CLIMB = 12;

    static void prepare(Mob mob) {
        mob.removeAllGoals(goal -> true);
        ((MobAccessor) mob).slopEvents$targets().removeAllGoals(goal -> true);
        if (mob instanceof Vindicator raider) {
            raider.setCanJoinRaid(false);
            raider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            raider.setDropChance(EquipmentSlot.MAINHAND, 0);
        }
        mob.setAggressive(true);
    }

    private final EventRun run;
    private final ServerLevel level;
    private final Approach approach;
    final Breach breach;
    private final Map<UUID, ServerPlayer> players = new LinkedHashMap<>();
    private final Map<UUID, BlockPos> positions = new LinkedHashMap<>();
    private final List<Home> homes = new ArrayList<>();
    private int cursor;
    private int moveAfter;
    private long renew;

    Swarm(EventRun run, EntityType<? extends Mob> type, int blocks, int duration) {
        this.run = run;
        level = run.level;
        breach = new Breach(level, blocks, duration);
        approach = new Approach(level, breach, run.book.paths, type == EntityType.VINDICATOR);
    }

    void save(CompoundTag tag) {
        tag.putInt("blocks", breach.left);
        tag.putInt("breakTicks", breach.duration);
    }

    void pause() {
        approach.stop();
        breach.reset();
    }

    void tick() {
        players.clear();
        positions.clear();
        for (var player : level.players())
            if (run.nearby(player)) {
                players.put(player.getUUID(), player);
                positions.put(player.getUUID(), feet(player));
            }
        if (players.isEmpty()) return;
        approach.seek(positions);
        if (homes.isEmpty() || level.getGameTime() >= renew) {
            var sites = new ArrayList<Home>();
            boolean complete = true;
            for (var player : players.values()) {
                var survey = run.book.homes.near(player, run.event.radius());
                if (survey != null && !survey.ready(level, run.book.tickNumber)) {
                    complete = false;
                    continue;
                }
                var pos = player.blockPosition();
                var home = survey == null ? new Home(pos, 0) : survey.result(pos);
                if (!sites.contains(home)) sites.add(home);
            }
            if (complete) {
                homes.clear();
                homes.addAll(sites);
                renew = level.getGameTime() + 6000;
            }
        }
    }

    boolean ready() {
        return !homes.isEmpty();
    }

    BlockPos site(EntityType<?> type, int attempt) {
        return site(type, attempt, null);
    }

    private BlockPos site(EntityType<?> type, int attempt, Mob returning) {
        var home = homes.get(cursor++ % homes.size());
        double angle = level.random.nextDouble() * 2 * Math.PI;
        int min = Math.max(home.width() + 2, Math.min(12, run.event.radius() - 4));
        int max = Math.max(min, Math.min(24, run.event.radius() - 3));
        double distance = min + level.random.nextDouble() * (max - min);
        var p =
                home.center()
                        .offset(
                                (int) Math.round(Math.cos(angle) * distance),
                                0,
                                (int) Math.round(Math.sin(angle) * distance));
        // On steep or wooded ground random columns often hit trunks and cliffs.
        // Reuse the reachability search to try the nearer ring as well.
        if (attempt >= 24 && attempt % 3 != 0) {
            var candidate = approach.candidate();
            if (candidate != null
                    && candidate.distSqr(home.center()) >= 81
                    && candidate.distSqr(home.center()) <= 24 * 24)
                p = candidate.atY(home.center().getY());
        }
        var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        if (chunk == null) return null;
        for (var other : homes)
            if (Math.max(
                            Math.abs(p.getX() - other.center().getX()),
                            Math.abs(p.getZ() - other.center().getZ()))
                    <= other.width()) return null;
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) + 1;
        int dy = Math.abs(y - p.getY());
        p = p.atY(y);
        if (dy > CLIMB
                || approach.next(p) == null
                        && (dy > 3 || attempt < 40 && approach.preferConnected())) return null;
        var feet = Vec3.atBottomCenterOf(p);
        if (returning != null) {
            var center = home.center().getCenter();
            if (returning.position().subtract(center).multiply(1, 0, 1).dot(feet.subtract(center))
                    > 0) return null;
        }
        var box = type.getDimensions().makeBoundingBox(feet);
        if (!run.origin.closerToCenterThan(feet, run.event.radius() - 3)
                || !SpawnSites.clear(level, p, box, type, true)) return null;
        return unseen(box, feet, attempt >= 20) ? p : null;
    }

    private boolean unseen(AABB box, Vec3 feet, boolean behind) {
        if (SpawnSites.covered(level, box)) return true;
        if (!behind) return false;
        for (var player : level.players())
            if (player.distanceToSqr(feet) < 144
                    || player.getLookAngle().dot(feet.subtract(player.getEyePosition())) >= 0)
                return false;
        return true;
    }

    private void relocate(Mob mob, Progress progress) {
        if (run.elapsed < moveAfter || run.elapsed < progress.retry) return;
        moveAfter = run.elapsed + 1;
        progress.retry = run.elapsed + 20;
        if (!unseen(mob.getBoundingBox(), mob.position(), true)) return;
        for (int i = 0; i < 4; i++) {
            var p = site(mob.getType(), 20, mob);
            if (p == null) continue;
            mob.moveTo(p, mob.getYRot(), 0);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.fallDistance = 0;
            progress.unreached = 0;
            progress.landing = null;
            return;
        }
    }

    static final class Progress {
        private Vec3 last;
        private BlockPos landing;
        private int landingUntil;
        private int flankUntil;
        private int unreached;
        private int retry;

        boolean stalled(Mob mob) {
            if (mob.tickCount > 0 && mob.tickCount % 25 == 0) {
                if (last != null && mob.distanceToSqr(last) < 0.64) flankUntil = mob.tickCount + 32;
                last = mob.position();
            }
            return mob.tickCount < flankUntil;
        }
    }

    void direct(Mob mob, Progress progress) {
        if (players.isEmpty() || !mob.isAlive()) return;
        if (mob.isInWater()) mob.getJumpControl().jump();
        var pos = feet(mob);
        var route = approach.next(pos);
        var target = route == null ? null : players.get(route.player());
        ServerPlayer nearest = null;
        ServerPlayer melee = null;
        double best = Double.MAX_VALUE;
        for (var player : players.values()) {
            double distance = mob.distanceToSqr(player);
            if (distance < 16
                    && (melee == null || distance < mob.distanceToSqr(melee))
                    && mob.isWithinMeleeAttackRange(player)
                    && mob.hasLineOfSight(player)) melee = player;
            if (distance < best) {
                nearest = player;
                best = distance;
            }
        }
        if (melee != null) {
            mob.setTarget(melee);
            progress.unreached = 0;
            breach.forget(mob);
            mob.getLookControl().setLookAt(melee, 30, 30);
            if ((run.elapsed + mob.getId()) % 20 == 0 && mob.canAttack(melee)) {
                mob.swing(InteractionHand.MAIN_HAND);
                mob.doHurtTarget(melee);
            }
            return;
        }
        mob.setTarget(target == null ? nearest : target);
        if (breach.tick(mob)) {
            progress.unreached = 0;
            return;
        }
        if (++progress.unreached >= 1200) relocate(mob, progress);
        if (!run.origin.closerToCenterThan(mob.position(), run.event.radius() - 3)) {
            move(mob, run.origin.getCenter(), 0.85);
            return;
        }
        // The feet cross the lip before the body drops. Finish that step instead
        // of turning back as soon as the block beneath the feet is air.
        if (progress.landing != null) {
            if (pos.getY() > progress.landing.getY() && mob.tickCount < progress.landingUntil) {
                move(mob, Vec3.atBottomCenterOf(progress.landing), 0.85);
                return;
            }
            progress.landing = null;
        }
        if (target != null
                && (!breach.busy() || route.breaks() == 0)
                && (mob.isInWater() || !progress.stalled(mob))) {
            var next = route.next();
            if (next.equals(pos)) {
                move(mob, target.position(), 0.85);
                return;
            }
            if (approach.walkable(next)) {
                if (next.getY() < pos.getY()) {
                    progress.landing = next;
                    progress.landingUntil = mob.tickCount + 12;
                }
                if (next.getY() > pos.getY() && Home.state(level, pos).is(Blocks.LADDER)) {
                    mob.getJumpControl().jump();
                    // Keep a grip on the rung. A normal forward jump carries the mob
                    // sideways off a narrow ladder before move control can turn.
                    var center = pos.getCenter().subtract(mob.position());
                    mob.setDeltaMovement(center.x * 0.2, mob.getDeltaMovement().y, center.z * 0.2);
                    return;
                }
                move(mob, Vec3.atBottomCenterOf(next), 0.85);
                return;
            }
            var wall = approach.passable(next) ? next.above() : next;
            if (!run.waves.breaking() && breach.work(mob, wall)) return;
        }
        flank(mob, target == null ? nearest : target);
    }

    private BlockPos feet(LivingEntity mob) {
        var pos = mob.blockPosition();
        var state = Home.state(level, pos);
        if (state.isAir() && !mob.onGround() && Home.state(level, pos.below()).is(Blocks.WATER))
            return pos.below();
        if (mob.isInWater() && Home.state(level, pos.above()).is(Blocks.WATER)) return pos.above();
        return Approach.partial(state) ? pos.above() : pos;
    }

    private static void move(Mob mob, Vec3 at, double speed) {
        mob.getMoveControl().setWantedPosition(at.x, at.y, at.z, mob.isInWater() ? 1.5 : speed);
    }

    // Sweep the other sides, then gather beyond the wall and keep circling.
    private void flank(Mob mob, ServerPlayer player) {
        var pos = feet(mob);
        var delta = mob.position().subtract(player.position());
        double distance = Math.sqrt(delta.horizontalDistanceSqr());
        int phase = mob.tickCount + mob.getId() % 40;
        double ring =
                phase < 160 && !breach.busy()
                        ? 5
                        : Math.max(8, homes.getFirst().width() + 2) + 2 * Math.sin(phase * 0.05);
        double turn = (mob.getId() & 1) == 0 ? 1 : -1;
        double angle = Math.atan2(delta.z, delta.x) + turn * 0.65;
        var aim = player.position().add(Math.cos(angle) * ring, 0, Math.sin(angle) * ring);
        var stride = aim.subtract(mob.position()).multiply(1, 0, 1).normalize();
        // Steer smoothly in the open. At corners try the clear side instead.
        if (approach.walkable(
                BlockPos.containing(
                        mob.getX() + stride.x * 1.5, pos.getY(), mob.getZ() + stride.z * 1.5))) {
            move(mob, mob.position().add(stride.scale(1.5)), distance > ring + 3 ? 0.85 : 0.6);
        } else {
            BlockPos best = null;
            for (var side : Direction.Plane.HORIZONTAL) {
                var step = pos.relative(side);
                if (approach.walkable(step)
                        && (best == null || step.distToCenterSqr(aim) < best.distToCenterSqr(aim)))
                    best = step;
            }
            if (best != null)
                move(mob, Vec3.atBottomCenterOf(best), distance > ring + 3 ? 0.85 : 0.6);
        }
        mob.getLookControl().setLookAt(player, 30, 30);
        if (phase % 52 == 0) mob.swing(InteractionHand.MAIN_HAND);
    }
}
