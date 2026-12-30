package io.github.virtuouz.slop.combat.impl;

import net.minecraft.world.phys.Vec3;

/** The sums of blocking, apart from the world so that they can be tested alone. */
final class BlockRules {
    private BlockRules() {}

    static boolean heavy(float prevented) {
        return prevented >= 6;
    }

    static long ticks(double seconds) {
        return Math.round(seconds * 20);
    }

    /** Whether a raise at {@code now} may be perfect: not too soon after the last lowering. */
    static boolean fresh(long now, long loweredAt, double rearmSeconds) {
        return now - loweredAt >= ticks(rearmSeconds);
    }

    /** Whether a hit at {@code now} is perfectly timed for a raise that may be. */
    static boolean perfect(long now, long raisedAt, boolean fresh, double seconds) {
        return fresh && now - raisedAt <= ticks(seconds);
    }

    static double cost(BlockSettings settings, double prevented) {
        return cost(settings, prevented, 1);
    }

    /**
     * @param share how much of a whole swing the blow is, so that several small ones don't each
     *     cost what every hit costs
     */
    static double cost(BlockSettings settings, double prevented, double share) {
        return Math.min(
                settings.costMax(),
                settings.costBase() * Math.min(1, share) + settings.costPerDamage() * prevented);
    }

    /**
     * The part of a hit that a weapon's block lets through. Whatever makes blocks better comes
     * together here, and more than {@code max_reduction} is never prevented, except by a weapon
     * whose moveset does so by itself.
     *
     * @param reduction what the moveset prevents
     * @param better factor on what gets through, from armor and weapon together
     */
    static double leak(BlockSettings settings, double reduction, double better) {
        double own = 1 - reduction;
        return Math.clamp(own * better, Math.min(own, 1 - settings.maxReduction()), 1);
    }

    /** What a weapon's block costs with the factor of armor and weapon together. */
    static double weaponCost(BlockSettings settings, double prevented, double cheaper) {
        return weaponCost(settings, prevented, cheaper, 1);
    }

    static double weaponCost(
            BlockSettings settings, double prevented, double cheaper, double share) {
        return cost(settings, prevented, share) * Math.max(cheaper, settings.minCostFactor());
    }

    /**
     * Whether the source is within the opening in front. Height doesn't count, and a source right
     * where the defender stands is in front of nothing, as with vanilla's shields.
     *
     * @param look the way the defender faces, level
     * @param angle the whole opening in degrees
     */
    static boolean inFront(Vec3 look, Vec3 defender, Vec3 source, double angle) {
        Vec3 way = source.subtract(defender).multiply(1, 0, 1);
        if (angle >= 360) {
            return true;
        }
        // A little extra, so that rounding doesn't decide what is exactly on the edge.
        return way.lengthSqr() > 1.0E-8
                && way.normalize().dot(look) >= Math.cos(Math.toRadians(angle / 2)) - 1.0E-6;
    }
}
