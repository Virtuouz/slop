package io.github.virtuouz.slop.combat.impl;

/**
 * One player's stamina. Only what was left after the last use is kept, and what has come back since
 * is worked out when asked. So nothing has to tick, and time away counts like time spent playing.
 */
final class StaminaPool {
    private static final double EPSILON = 1.0E-6;

    // More than any maximum: a new pool is full.
    private double left = Double.MAX_VALUE;
    private long usedAt;
    // How much of the usual delay the last use has. Kept with it, so that whatever changes the
    // factor later neither gives nor takes any stamina.
    private double delayFactor = 1;

    /**
     * @param perTick what comes back each tick
     * @param delay how many ticks after a use nothing comes back
     */
    double get(long now, double max, double perTick, double delay) {
        double back = Math.max(0, now - usedAt - delay * delayFactor) * perTick;
        return Math.min(max, left + back);
    }

    /**
     * Takes {@code cost}, or returns false and takes nothing if there isn't that much.
     *
     * @param factor on the delay after this use
     */
    boolean spend(long now, double cost, double max, double perTick, double delay, double factor) {
        if (cost <= 0) {
            return true;
        }
        double have = get(now, max, perTick, delay);
        if (have < cost - EPSILON) {
            return false;
        }
        left = Math.max(0, have - cost);
        usedAt = now;
        delayFactor = factor;
        return true;
    }
}
