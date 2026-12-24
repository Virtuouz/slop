package io.github.virtuouz.slop.weapons.api.score;

final class Checks {
    private Checks() {}

    static void notNegative(String name, double value) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    name + ": must be a finite number of at least 0, but is " + value);
        }
    }

    static void positive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                    name + ": must be a finite number above 0, but is " + value);
        }
    }
}
