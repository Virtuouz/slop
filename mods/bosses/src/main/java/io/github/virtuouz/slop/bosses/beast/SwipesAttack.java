package io.github.virtuouz.slop.bosses.beast;

import static io.github.virtuouz.slop.bosses.beast.BeastNumbers.count;
import static io.github.virtuouz.slop.bosses.beast.BeastNumbers.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Swipes with one scythe or both, one to three in a row. While she raises the blade she bursts up
 * to her prey and turns with it. Shortly before the blow she stands, the edge of what it will reach
 * lies on the ground, and from then on she doesn't turn any more: a step back or behind her, or a
 * roll, is enough. The next one begins where the last ended.
 */
final class SwipesAttack extends BeastAttack<SwipesAttack.Numbers> {
    /**
     * Distances are in blocks.
     *
     * @param least swipes in a row, and {@code most}
     * @param warnSeconds from raising the blade to the first blow
     * @param followSeconds the same for each after it
     * @param lockSeconds before each blow she neither turns nor moves any more
     * @param reach of her blades
     * @param degrees how wide a swipe with one scythe is, and {@code bothDegrees} with both
     * @param burstSpeed blocks a second, while she closes in
     * @param stopDistance as near as this she comes
     * @param chainRange if her prey is farther away, no other swipe follows
     */
    record Numbers(
            int least,
            int most,
            double warnSeconds,
            double followSeconds,
            double lockSeconds,
            double reach,
            double degrees,
            double bothDegrees,
            double burstSpeed,
            double stopDistance,
            double chainRange,
            double damage,
            double bothDamage) {
        static final Numbers USUAL =
                new Numbers(1, 3, 0.9, 0.65, 0.45, 4.6, 130, 170, 12, 3.2, 9, 22, 25);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        count("least", 1, 10, USUAL.least)
                                                .forGetter(Numbers::least),
                                        count("most", 1, 10, USUAL.most).forGetter(Numbers::most),
                                        number("warn_seconds", 0.65, 5, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("follow_seconds", 0.5, 5, USUAL.followSeconds)
                                                .forGetter(Numbers::followSeconds),
                                        number("lock_seconds", 0.05, 5, USUAL.lockSeconds)
                                                .forGetter(Numbers::lockSeconds),
                                        number("reach", 1, 16, USUAL.reach)
                                                .forGetter(Numbers::reach),
                                        number("degrees", 10, 360, USUAL.degrees)
                                                .forGetter(Numbers::degrees),
                                        number("both_degrees", 10, 360, USUAL.bothDegrees)
                                                .forGetter(Numbers::bothDegrees),
                                        number("burst_speed", 0, 40, USUAL.burstSpeed)
                                                .forGetter(Numbers::burstSpeed),
                                        number("stop_distance", 1, 16, USUAL.stopDistance)
                                                .forGetter(Numbers::stopDistance),
                                        number("chain_range", 0, 64, USUAL.chainRange)
                                                .forGetter(Numbers::chainRange),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("both_damage", 0, 1000, USUAL.bothDamage)
                                                .forGetter(Numbers::bothDamage))
                                .apply(i, Numbers::new));

        @Nullable
        String problem() {
            if (least > most) {
                return "least is more than most";
            }
            return lockSeconds >= Math.min(warnSeconds, followSeconds)
                    ? "lock_seconds has to be less than warn_seconds and follow_seconds"
                    : null;
        }
    }

    private enum Side {
        RIGHT,
        LEFT,
        BOTH
    }

    private static final float TURN = 18;
    // One in so many swipes is with both.
    private static final int BOTH_OF = 4;

    private int left;
    // The tick from which she stands, and in which the blow is over.
    private int locked;
    private int done;

    SwipesAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        if (target() == null) {
            return false;
        }
        BeastBehavior.halt(boss);
        left = settings.least() + boss.getRandom().nextInt(settings.most() - settings.least() + 1);
        Side side =
                boss.getRandom().nextInt(BOTH_OF) == 0
                        ? Side.BOTH
                        : boss.getRandom().nextBoolean() ? Side.RIGHT : Side.LEFT;
        swipe(side, null);
        return true;
    }

    private static Clip clip(Side side, @Nullable Side before) {
        if (before == null) {
            return switch (side) {
                case RIGHT -> BeastClips.RIGHT;
                case LEFT -> BeastClips.LEFT;
                case BOTH -> BeastClips.BOTH;
            };
        }
        return switch (side) {
            case RIGHT -> BeastClips.RIGHT_AFTER_LEFT;
            case LEFT -> BeastClips.LEFT_AFTER_RIGHT;
            case BOTH ->
                    before == Side.RIGHT ? BeastClips.BOTH_AFTER_RIGHT : BeastClips.BOTH_AFTER_LEFT;
        };
    }

    private void swipe(Side side, @Nullable Side before) {
        left--;
        Clip clip = clip(side, before);
        // With both she raises them a little longer.
        Clip usual = before == null ? BeastClips.RIGHT : BeastClips.RIGHT_AFTER_LEFT;
        double warn = before == null ? settings.warnSeconds() : settings.followSeconds();
        int hit = tick + ticks(warn) + clip.moment() - usual.moment();
        int lock = ticks(settings.lockSeconds());
        locked = hit - lock;
        done = hit + BLOW;
        Cue cue = cue(hit).warned(lock).clip(clip).mark(() -> lock(side, hit));
        cue.sound(
                boss::position, SoundEvents.TRIDENT_RETURN, 1.5F, side == Side.BOTH ? 0.5F : 0.7F);
        if (side != Side.LEFT) {
            swing(hit, true);
        }
        if (side != Side.RIGHT) {
            swing(hit, false);
        }
        at(hit + BeastClips.NEXT, () -> next(side));
        at(
                cue.clipEnd(),
                () -> {
                    if (tick >= done && left <= 0) {
                        finish();
                    }
                });
    }

    /** From here on it is certain what the blow will reach. */
    private void lock(Side side, int hit) {
        BeastBehavior.halt(boss);
        boolean both = side == Side.BOTH;
        Arc arc =
                new Arc(
                        boss.position(),
                        boss.getYRot(),
                        settings.reach() * boss.getScale(),
                        (both ? settings.bothDegrees() : settings.degrees()) / 2,
                        both ? 0 : side == Side.RIGHT ? 1 : -1);
        blow(arc, hit, hit - tick, both ? settings.bothDamage() : settings.damage());
    }

    private void next(Side before) {
        LivingEntity target = target();
        boolean near =
                target != null
                        && boss.distanceTo(target) <= settings.chainRange() * boss.getScale();
        // Nothing follows one with both: she is wound up in herself.
        if (left <= 0 || !near || before == Side.BOTH) {
            left = 0;
            return;
        }
        Side other = before == Side.RIGHT ? Side.LEFT : Side.RIGHT;
        swipe(left == 1 && boss.getRandom().nextInt(BOTH_OF) < 2 ? Side.BOTH : other, before);
    }

    @Override
    protected void act() {
        LivingEntity target = target();
        if (target == null || tick >= locked) {
            BeastBehavior.halt(boss);
            return;
        }
        BeastBehavior.turn(boss, target.position(), TURN);
        Vec3 way = target.position().subtract(boss.position()).multiply(1, 0, 1);
        double far = way.length() - settings.stopDistance() * boss.getScale();
        Vec3 step =
                far <= 0
                        ? Vec3.ZERO
                        : way.normalize().scale(Math.min(far, settings.burstSpeed() / 20));
        if (!Ground.safeStep(boss, step)) {
            step = Vec3.ZERO;
        }
        boss.setDeltaMovement(step.x, boss.getDeltaMovement().y, step.z);
    }
}
