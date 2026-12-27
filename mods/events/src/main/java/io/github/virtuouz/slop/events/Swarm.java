package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.events.mixin.MobAccessor;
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
import net.minecraft.world.phys.Vec3;

final class Swarm {
    interface Context extends EventActions.Context {
        void swarm(EntityType<? extends Mob> type, int count, int extra, int blocks, int duration);
    }

    static EntityType<? extends Mob> type(ResourceLocation id) {
        if (id.equals(EntityType.getKey(EntityType.VINDICATOR))) return EntityType.VINDICATOR;
        if (id.equals(EntityType.getKey(EntityType.ENDERMITE))) return EntityType.ENDERMITE;
        throw new IllegalArgumentException("Unsafe swarm mob " + id);
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var fields = new Fields(json, "mob", "count", "per_player", "blocks", "break_ticks");
        var type = type(fields.id("mob"));
        int count = fields.number("count", 1, 128, 6);
        int extra = fields.number("per_player", 0, 128, 2);
        int blocks = fields.number("blocks", 0, 8, 2);
        int duration = fields.number("break_ticks", 60, 1200, 160);
        return () ->
                (context, resumed) -> {
                    if (!resumed) ((Context) context).swarm(type, count, extra, blocks, duration);
                };
    }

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
    private Home home;
    private ServerPlayer target;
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
        target = null;
        for (var player : level.players()) {
            if (!run.nearby(player)) continue;
            if (target == null || player.getUUID().equals(run.anchor)) target = player;
        }
        if (target == null) return;
        if (home == null || level.getGameTime() >= renew) {
            var survey = run.book.homes.near(target, run.event.radius());
            if (survey == null || survey.ready(level, run.book.tickNumber)) {
                var pos = target.blockPosition();
                home = survey == null ? new Home(pos, 0) : survey.result(pos);
                renew = level.getGameTime() + 6000;
            }
        }
        if (home != null) approach.seek(feet(target));
    }

    boolean ready() {
        return home != null;
    }

    BlockPos site(EntityType<?> type, int attempt) {
        double angle = level.random.nextDouble() * 2 * Math.PI;
        int min = Math.max(home.width() + 3, Math.min(12, run.event.radius() - 1));
        int max = Math.max(min, Math.min(24, run.event.radius() - 1));
        double distance = min + level.random.nextDouble() * (max - min);
        var p =
                home.center()
                        .offset(
                                (int) Math.round(Math.cos(angle) * distance),
                                0,
                                (int) Math.round(Math.sin(angle) * distance));
        var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        if (chunk == null
                || Math.max(
                                Math.abs(p.getX() - home.center().getX()),
                                Math.abs(p.getZ() - home.center().getZ()))
                        <= home.width()) return null;
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) + 1;
        if (Math.abs(y - p.getY()) > 3) return null;
        p = p.atY(y);
        var feet = Vec3.atBottomCenterOf(p);
        var box = type.getDimensions().makeBoundingBox(feet);
        if (!run.origin.closerToCenterThan(feet, run.event.radius())
                || !SpawnSites.clear(level, p, box, type)) return null;
        if (SpawnSites.covered(level, box)) return p;
        if (attempt < 20) return null;
        for (var player : level.players())
            if (player.distanceToSqr(feet) < 144
                    || player.getLookAngle().dot(feet.subtract(player.getEyePosition())) >= 0)
                return null;
        return p;
    }

    static final class Progress {
        private Vec3 last;
        private int flankUntil;

        boolean stalled(Mob mob) {
            if (mob.tickCount % 25 == 0) {
                if (last != null && mob.distanceToSqr(last) < 0.64) flankUntil = mob.tickCount + 32;
                last = mob.position();
            }
            return mob.tickCount < flankUntil;
        }
    }

    void direct(Mob mob, Progress progress) {
        if (target == null || !mob.isAlive()) return;
        ServerPlayer nearest = target;
        for (var player : level.players())
            if (run.nearby(player) && mob.distanceToSqr(player) < mob.distanceToSqr(nearest))
                nearest = player;
        mob.setTarget(nearest);
        if (mob.isWithinMeleeAttackRange(nearest) && mob.hasLineOfSight(nearest)) {
            breach.forget(mob);
            mob.getLookControl().setLookAt(nearest, 30, 30);
            if ((run.elapsed + mob.getId()) % 20 == 0 && mob.canAttack(nearest)) {
                mob.swing(InteractionHand.MAIN_HAND);
                mob.doHurtTarget(nearest);
            }
            return;
        }
        if (breach.tick(mob)) return;
        var pos = feet(mob);
        var next = approach.next(pos);
        if (next != null && !breach.busy() && !progress.stalled(mob)) {
            if (next.equals(pos)) {
                move(mob, target.position(), 0.85);
                return;
            }
            if (approach.walkable(next)) {
                move(mob, Vec3.atBottomCenterOf(next), 0.85);
                return;
            }
            var wall = approach.passable(next) ? next.above() : next;
            if (!run.waves.breaking() && breach.work(mob, wall)) return;
        }
        flank(mob, target);
    }

    private BlockPos feet(LivingEntity mob) {
        var pos = mob.blockPosition();
        return Home.state(level, pos).is(Blocks.DIRT_PATH) ? pos.above() : pos;
    }

    private static void move(Mob mob, Vec3 at, double speed) {
        mob.getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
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
                        : Math.max(8, home.width() + 2) + 2 * Math.sin(phase * 0.05);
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
