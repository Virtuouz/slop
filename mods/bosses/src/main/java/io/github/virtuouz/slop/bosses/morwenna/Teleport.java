package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * She sinks into her pool, is gone for a moment and rises elsewhere. The pool she left behind holds
 * whoever stands in it for a while.
 */
final class Teleport {
    private static final ResourceKey<DamageType> HANDS =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id("drowned_hands"));
    private static final int TRIES = 64;
    // Between her and where she was aimed for, or from a decoy to her, at least this.
    private static final double APART = 5;
    // Between the several pools late in the fight: far enough that they don't run into each other.
    private static final double POOLS_APART = 8;
    // How much higher or lower than she is a place may be.
    private static final double HEIGHT = 6;
    // How often the hands hurt, and for how long their hold lasts after someone gets out.
    private static final int HURT_TICKS = 20;
    private static final int HOLD_TICKS = 5;
    private static final int HOLD_LEVEL = 3;
    // What is left of the pool she left, just before it closes.
    private static final float SMALLEST = 0.5F;
    // Where its hands come up, from its middle.
    private static final double[][] HANDS_AT = {{1.4, 0.6}, {-1.1, 1.3}, {-1.5, -0.9}, {0.8, -1.6}};
    private static final int HAND_RISE_TICKS = 28;
    private static final int HAND_SINK_TICKS = 20;

    // Ticks since she started to sink, or -1.
    private int tick = -1;
    private Vec3 to = Vec3.ZERO;
    // How large the pool is drawn where she goes, and where she is: smaller on uneven ground.
    private float toShare = 1;
    private float share = 1;
    private float poolShare = 1;
    // Her pool where her own, at full size, would not fit.
    @Nullable private BossProp under;
    private Vec3 pool = Vec3.ZERO;
    private int poolLeft;
    @Nullable private BossProp poolProp;
    private final List<BossProp> poolHands = new ArrayList<>();
    private final List<BossProp> decoys = new ArrayList<>();

    boolean isMoving() {
        return tick >= 0;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** Starts to sink, if there is somewhere to rise. */
    boolean start(Boss boss, TeleportSettings settings, List<ServerPlayer> fighters) {
        Spot place = find(boss, settings, fighters, List.of(boss.position()), APART);
        if (place == null) {
            return false;
        }
        to = place.at();
        toShare = place.share();
        tick = 0;
        boss.play("sink", ticks(settings.downSeconds()) + ticks(settings.goneSeconds()));
        return true;
    }

    void tick(Boss boss, TeleportSettings settings, List<ServerPlayer> fighters) {
        hold(boss, settings);
        standIn(boss);
        if (tick < 0) {
            return;
        }
        tick++;
        int down = Math.max(1, ticks(settings.downSeconds()));
        int back = down + Math.max(1, ticks(settings.goneSeconds()));
        if (tick == down) {
            leave(boss, settings, back - down);
        } else if (tick == back) {
            rise(boss, settings, fighters);
        } else if (tick >= back + ticks(settings.upSeconds())) {
            tick = -1;
        }
    }

    private void leave(Boss boss, TeleportSettings settings, int gone) {
        pool = boss.position();
        poolShare = share;
        share = 1;
        discard(under);
        under = null;
        poolLeft = ticks(settings.poolSeconds());
        clearPool();
        boss.stopAnimation();
        // A little longer than needed: it is this that brings her back.
        boss.vanish(gone + 10);
        boss.jumpTo(to);
    }

    private void rise(Boss boss, TeleportSettings settings, List<ServerPlayer> fighters) {
        boss.comeBack();
        share = toShare;
        standIn(boss);
        int up = Math.max(1, ticks(settings.upSeconds()));
        boss.play("rise", up);
        if (boss.phase() < MorwennaBehavior.LATE_PHASE) {
            return;
        }
        List<Vec3> taken = new ArrayList<>(List.of(to));
        for (int i = 0; i < settings.decoys(); i++) {
            Spot spot = find(boss, settings, fighters, taken, POOLS_APART);
            if (spot != null) {
                Vec3 place = spot.at();
                taken.add(place);
                BossProp decoy = boss.addProp("pool", place, boss.getYRot());
                if (decoy != null) {
                    decoy.shrink(spot.share());
                    decoy.removeAfter(up + HAND_SINK_TICKS);
                    decoys.add(decoy);
                    // As at the true one, so that only she herself gives it away.
                    for (BossProp hand : hands(boss, place, spot.share())) {
                        hand.removeAfter(up + HAND_SINK_TICKS);
                        hand.play("sink", HAND_SINK_TICKS, up);
                        decoys.add(hand);
                    }
                }
            }
        }
    }

    /** Hands that come up out of a pool. */
    private static List<BossProp> hands(Boss boss, Vec3 pool, float share) {
        List<BossProp> hands = new ArrayList<>();
        double scale = boss.getScale() * share;
        for (double[] at : HANDS_AT) {
            BossProp hand =
                    boss.addProp(
                            "hand",
                            pool.add(at[0] * scale, 0, at[1] * scale),
                            boss.getRandom().nextFloat() * 360);
            if (hand != null) {
                hand.play("rise", HAND_RISE_TICKS);
                hands.add(hand);
            }
        }
        return hands;
    }

    /**
     * Her own pool is part of her model, at full size. Where that wouldn't fit, it is left out and
     * a smaller one lies under her.
     */
    private void standIn(Boss boss) {
        boss.hideBone("pool", share < 1);
        if (share < 1 && !boss.isGone() && (under == null || under.isRemoved())) {
            under = boss.addProp("pool", boss.position(), boss.getYRot());
            if (under != null) {
                under.shrink(share);
            }
        }
    }

    /** Somewhere to rise. */
    record Spot(Vec3 at, float share, int ground) {}

    /**
     * How much ground a place needs.
     *
     * @param radius all of it solid and dry this far around
     * @param step with at most this much difference in height
     */
    private record Ground(double radius, int step) {}

    // Looked for in this order: 9 blocks wide and flat, 7 wide, 5 wide.
    private static final List<Ground> GROUNDS =
            List.of(new Ground(4.5, 0), new Ground(3.5, 1), new Ground(2.5, 2));
    // Where it isn't all flat, at least this far around her is.
    private static final double FLAT = 1.5;
    // How far her pool reaches at full size.
    private static final double POOL_REACH = 4;

    /**
     * Somewhere to rise, or null: far enough from all players, in sight of one, and on the best
     * ground there is within reach.
     */
    @Nullable
    private static Spot find(
            Boss boss,
            TeleportSettings settings,
            List<ServerPlayer> fighters,
            List<Vec3> taken,
            double apart) {
        if (fighters.isEmpty()) {
            return null;
        }
        ServerLevel level = (ServerLevel) boss.level();
        Vec3 home = boss.home() == null ? boss.position() : boss.home();
        for (int number = 0; number < GROUNDS.size(); number++) {
            for (int i = 0; i < TRIES; i++) {
                ServerPlayer from = fighters.get(boss.getRandom().nextInt(fighters.size()));
                double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                double away =
                        settings.minDistance()
                                + boss.getRandom().nextDouble()
                                        * (settings.maxDistance() - settings.minDistance());
                Vec3 aim = from.position().add(away * Math.cos(angle), 0, away * Math.sin(angle));
                // From about the player's height, and in the middle of a block.
                Vec3 place =
                        Pillars.ground(
                                level,
                                new Vec3(Math.floor(aim.x) + 0.5, aim.y, Math.floor(aim.z) + 0.5));
                if (place == null
                        || Math.abs(place.y - boss.getY()) > HEIGHT
                        || across(place, home) > settings.arenaRadius()
                        || taken.stream().anyMatch(other -> across(place, other) < apart)) {
                    continue;
                }
                double nearest =
                        fighters.stream()
                                .mapToDouble(p -> across(place, p.position()))
                                .min()
                                .orElse(0);
                if (nearest < settings.minDistance() || nearest > settings.maxDistance()) {
                    continue;
                }
                float share = fits(boss, place, GROUNDS.get(number));
                if (share > 0 && seen(level, from, place.add(0, boss.getBbHeight() * 0.75, 0))) {
                    return new Spot(place, share, number);
                }
            }
        }
        return null;
    }

    private static double across(Vec3 from, Vec3 to) {
        return from.subtract(to).horizontalDistance();
    }

    /**
     * The size her pool can have here, or 0 if the ground won't do: every column needs solid ground
     * near the height of her feet, so never a drop, and no lava or water; and she needs room.
     */
    private static float fits(Boss boss, Vec3 feet, Ground need) {
        ServerLevel level = (ServerLevel) boss.level();
        double radius = need.radius() * boss.getScale();
        int reach = (int) Math.ceil(radius);
        BlockPos middle = BlockPos.containing(feet.x, feet.y + 0.5, feet.z);
        int low = 0;
        int high = 0;
        double uneven = Double.MAX_VALUE;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z > radius * radius) {
                    continue;
                }
                Integer height = height(level, middle.offset(x, 0, z), need.step());
                if (height == null) {
                    return 0;
                }
                low = Math.min(low, height);
                high = Math.max(high, height);
                if (height != 0) {
                    uneven = Math.min(uneven, Math.sqrt(x * x + z * z));
                }
            }
        }
        AABB room = boss.getType().getDimensions().scale(boss.getScale()).makeBoundingBox(feet);
        if (high - low > need.step()
                || uneven <= FLAT * boss.getScale()
                || !level.noCollision(room)) {
            return 0;
        }
        // Clear of the steps.
        double flat = Math.min(uneven, need.radius() * boss.getScale()) / boss.getScale();
        return (float) Math.clamp(flat / POOL_REACH, 0.5, 1);
    }

    /** How far the ground of a column is above her feet, at most a step, or null if unfit. */
    @Nullable
    private static Integer height(ServerLevel level, BlockPos feet, int step) {
        if (!level.isLoaded(feet)) {
            return null;
        }
        for (int dy = step; dy >= -step; dy--) {
            BlockPos at = feet.above(dy);
            BlockPos below = at.below();
            if (!level.getFluidState(at).isEmpty() || !level.getFluidState(below).isEmpty()) {
                return null;
            }
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                    && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                return dy;
            }
        }
        return null;
    }

    private static boolean seen(ServerLevel level, ServerPlayer player, Vec3 at) {
        return level.clip(
                                new ClipContext(
                                        player.getEyePosition(),
                                        at,
                                        ClipContext.Block.VISUAL,
                                        ClipContext.Fluid.NONE,
                                        player))
                        .getType()
                == HitResult.Type.MISS;
    }

    /** The pool she left: its hands slow and hurt whoever stands in it. */
    private void hold(Boss boss, TeleportSettings settings) {
        if (poolLeft <= 0) {
            return;
        }
        // It shrinks, and with it how far its hands reach.
        float size =
                poolShare
                        * Math.min(
                                1,
                                SMALLEST
                                        + (1 - SMALLEST)
                                                * poolLeft
                                                / Math.max(1, ticks(settings.poolSeconds())));
        // It isn't saved, so also after a restart.
        if (poolProp == null || poolProp.isRemoved()) {
            clearPool();
            poolProp = boss.addProp("pool", pool, boss.getYRot());
            if (poolProp != null) {
                poolProp.removeAfter(poolLeft);
                poolHands.addAll(hands(boss, pool, size));
                poolHands.forEach(hand -> hand.removeAfter(poolLeft));
            }
        }
        if (poolProp != null) {
            poolProp.shrink(size);
        }
        if (poolLeft == HAND_SINK_TICKS) {
            poolHands.forEach(hand -> hand.play("sink", HAND_SINK_TICKS));
        }
        ServerLevel level = (ServerLevel) boss.level();
        double radius = settings.poolRadius() * boss.getScale() * size;
        AABB reach = new AABB(pool, pool).inflate(radius, 0.5, radius).move(0, 0.5, 0);
        for (LivingEntity held : level.getEntitiesOfClass(LivingEntity.class, reach)) {
            if (across(held.position(), pool) > radius || Followers.sameSide(boss, held)) {
                continue;
            }
            held.addEffect(
                    new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, HOLD_TICKS, HOLD_LEVEL, false, false));
            if (poolLeft % HURT_TICKS == 0) {
                held.hurt(
                        new DamageSource(
                                level.registryAccess()
                                        .registryOrThrow(Registries.DAMAGE_TYPE)
                                        .getHolderOrThrow(HANDS),
                                boss),
                        (float) settings.poolDamage());
            }
        }
        poolLeft--;
    }

    private static void discard(@Nullable BossProp prop) {
        if (prop != null) {
            prop.discard();
        }
    }

    private void clearPool() {
        if (poolProp != null) {
            poolProp.discard();
            poolProp = null;
        }
        poolHands.forEach(BossProp::discard);
        poolHands.clear();
    }

    /** Before she is gone, it can still be broken off. */
    void cancel(Boss boss, TeleportSettings settings) {
        if (tick >= 0 && tick < ticks(settings.downSeconds())) {
            boss.stopAnimation();
            tick = -1;
        }
    }

    /** She gave up, and is back where her own pool fits. */
    void reset(Boss boss) {
        stop();
        discard(under);
        under = null;
        share = 1;
        boss.hideBone("pool", false);
    }

    /** She died or gave up: all but the pool she lies in goes. */
    void stop() {
        tick = -1;
        poolLeft = 0;
        clearPool();
        decoys.forEach(BossProp::discard);
        decoys.clear();
    }

    /** She may be saved while gone, and then has to rise; before that, the move is dropped. */
    void save(CompoundTag tag, TeleportSettings settings) {
        if (tick >= ticks(settings.downSeconds())) {
            tag.putInt("teleport", tick);
            put(tag, "teleport_to", to);
            tag.putFloat("teleport_share", toShare);
        }
        tag.putFloat("share", share);
        if (poolLeft > 0) {
            tag.putInt("pool_left", poolLeft);
            put(tag, "pool", pool);
            tag.putFloat("pool_share", poolShare);
        }
    }

    void load(CompoundTag tag) {
        tick = tag.contains("teleport") ? tag.getInt("teleport") : -1;
        to = get(tag, "teleport_to");
        toShare = tag.contains("teleport_share") ? tag.getFloat("teleport_share") : 1;
        share = tag.contains("share") ? tag.getFloat("share") : 1;
        poolShare = tag.contains("pool_share") ? tag.getFloat("pool_share") : 1;
        poolLeft = tag.getInt("pool_left");
        pool = get(tag, "pool");
    }

    private static void put(CompoundTag tag, String name, Vec3 at) {
        tag.putDouble(name + "_x", at.x);
        tag.putDouble(name + "_y", at.y);
        tag.putDouble(name + "_z", at.z);
    }

    private static Vec3 get(CompoundTag tag, String name) {
        return new Vec3(
                tag.getDouble(name + "_x"), tag.getDouble(name + "_y"), tag.getDouble(name + "_z"));
    }
}
