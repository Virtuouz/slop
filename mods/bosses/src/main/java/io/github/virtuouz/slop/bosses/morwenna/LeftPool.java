package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.follower.Followers;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The pool she left behind. For a while its hands slow and hurt whoever stands in it. */
final class LeftPool {
    static final int HAND_RISE_TICKS = 28;
    static final int HAND_SINK_TICKS = 20;

    // How often the hands hurt, and for how long their hold lasts after someone gets out.
    private static final int HURT_TICKS = 20;
    private static final int HOLD_TICKS = 5;
    private static final int HOLD_LEVEL = 3;
    // What is left of it just before it closes.
    private static final float SMALLEST = 0.5F;
    // Where the hands come up, from its middle.
    private static final double[][] HANDS_AT = {{1.4, 0.6}, {-1.1, 1.3}, {-1.5, -0.9}, {0.8, -1.6}};

    private final Vec3 at;
    private final float share;
    private int left;
    @Nullable private BossProp prop;
    private final List<BossProp> hands = new ArrayList<>();

    /**
     * @param share how large it was drawn while she stood in it
     */
    LeftPool(Vec3 at, float share, int ticks) {
        this.at = at;
        this.share = share;
        left = ticks;
    }

    boolean isOver() {
        return left <= 0;
    }

    void tick(Boss boss, TeleportAttack.Numbers settings, BiConsumer<LivingEntity, Double> hurt) {
        if (isOver()) {
            return;
        }
        // It shrinks, and with it how far its hands reach.
        float size =
                share
                        * Math.min(
                                1,
                                SMALLEST
                                        + (1 - SMALLEST)
                                                * left
                                                / Math.max(
                                                        1,
                                                        TeleportAttack.inTicks(
                                                                settings.poolSeconds())));
        // It isn't saved, so also after a restart.
        if (prop == null || prop.isRemoved()) {
            clear();
            prop = boss.addProp("pool", at, boss.getYRot());
            if (prop != null) {
                prop.removeAfter(left);
                hands.addAll(hands(boss, at, size));
                hands.forEach(hand -> hand.removeAfter(left));
            }
        }
        if (prop != null) {
            prop.shrink(size);
        }
        if (left == HAND_SINK_TICKS) {
            hands.forEach(hand -> hand.play("sink", HAND_SINK_TICKS));
        }
        double radius = settings.poolRadius() * boss.getScale() * size;
        AABB reach = new AABB(at, at).inflate(radius, 0.5, radius).move(0, 0.5, 0);
        for (LivingEntity held : boss.level().getEntitiesOfClass(LivingEntity.class, reach)) {
            if (RisingPlaces.across(held.position(), at) > radius
                    || Followers.sameSide(boss, held)) {
                continue;
            }
            held.addEffect(
                    new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, HOLD_TICKS, HOLD_LEVEL, false, false));
            if (left % HURT_TICKS == 0) {
                hurt.accept(held, settings.poolDamage());
            }
        }
        left--;
    }

    /** Hands that come up out of a pool. */
    static List<BossProp> hands(Boss boss, Vec3 pool, float share) {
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

    private void clear() {
        if (prop != null) {
            prop.discard();
            prop = null;
        }
        hands.forEach(BossProp::discard);
        hands.clear();
    }

    /** Before its time. */
    void close() {
        left = 0;
        clear();
    }

    void save(CompoundTag tag) {
        tag.putInt("pool_left", left);
        put(tag, "pool", at);
        tag.putFloat("pool_share", share);
    }

    /** The one that was saved, or null. */
    @Nullable
    static LeftPool load(CompoundTag tag) {
        return tag.contains("pool_left")
                ? new LeftPool(
                        get(tag, "pool"), tag.getFloat("pool_share"), tag.getInt("pool_left"))
                : null;
    }

    static void put(CompoundTag tag, String name, Vec3 at) {
        tag.putDouble(name + "_x", at.x);
        tag.putDouble(name + "_y", at.y);
        tag.putDouble(name + "_z", at.z);
    }

    static Vec3 get(CompoundTag tag, String name) {
        return new Vec3(
                tag.getDouble(name + "_x"), tag.getDouble(name + "_y"), tag.getDouble(name + "_z"));
    }
}
