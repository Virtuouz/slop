package io.github.virtuouz.slop.bosses.attack;

/**
 * Something that speaks for an attack, or against it: its weight is multiplied by a number that
 * depends on what is measured.
 *
 * @param settings the measure's own, as its codec read them
 * @param low the factor for {@code from} and all below
 * @param high the factor for {@code to} and all above. In between it goes evenly from one to the
 *     other
 */
record Consideration(
        String name,
        Measure<?> measure,
        Object settings,
        double from,
        double to,
        double low,
        double high) {
    double factor(double value) {
        if (Double.isNaN(value)) {
            return 1;
        }
        if (value >= to) {
            return high;
        }
        return value <= from ? low : low + (high - low) * (value - from) / (to - from);
    }
}
