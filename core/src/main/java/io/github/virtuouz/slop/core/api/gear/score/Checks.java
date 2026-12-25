package io.github.virtuouz.slop.core.api.gear.score;

public final class Checks {
    private Checks() {}

    public static void notNegative(String name, double value) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    name + ": must be a finite number of at least 0, but is " + value);
        }
    }

    public static void positive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                    name + ": must be a finite number above 0, but is " + value);
        }
    }
}
