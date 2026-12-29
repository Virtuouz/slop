package io.github.virtuouz.slop.core.impl.trait;

/**
 * Where the traits of all metals together end. Their changes are added, so no trait ever multiplies
 * with another.
 */
final class Limits {
    private static final double LEAST_DEALT = 0.5;
    private static final double MOST_DEALT = 1.6;
    private static final double LEAST_TAKEN = 0.8;
    private static final double MOST_TAKEN = 1.5;

    private Limits() {}

    static double dealt(double changes) {
        return within(LEAST_DEALT, 1 + changes, MOST_DEALT);
    }

    static double taken(double changes) {
        return within(LEAST_TAKEN, 1 + changes, MOST_TAKEN);
    }

    static double healing(double changes) {
        return within(0.25, 1 + changes, 1.25);
    }

    static double rollCost(double changes) {
        return within(0.5, 1 + changes, 2);
    }

    private static double within(double least, double value, double most) {
        return Math.max(least, Math.min(most, value));
    }
}
