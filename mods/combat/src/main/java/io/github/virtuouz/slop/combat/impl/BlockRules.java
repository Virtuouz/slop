package io.github.virtuouz.slop.combat.impl;

import net.minecraft.world.phys.Vec3;

/** The sums of blocking, apart from the world so that they can be tested alone. */
final class BlockRules {
    private BlockRules() {}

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
        return Math.min(
                settings.costMax(), settings.costBase() + settings.costPerDamage() * prevented);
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
