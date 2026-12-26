package io.github.virtuouz.slop.titles.impl;

/** The part of a bar that stays pale for a moment after health is lost. */
public final class Trail {
    private static final double WAITS = 14;
    // Of the whole bar in a tick.
    private static final double SPEED = 0.012;

    private double shown = -1;
    private double health;
    private double lostAt;
    private double before;

    /**
     * @param now in ticks, with parts of them
     * @return how far the pale part reaches
     */
    public double update(double newHealth, double now) {
        if (shown < 0 || newHealth >= shown) {
            shown = newHealth;
        } else {
            if (newHealth < health) {
                lostAt = now;
            }
            double falling = now - Math.max(before, lostAt + WAITS);
            if (falling > 0) {
                shown = Math.max(newHealth, shown - falling * SPEED);
            }
        }
        health = newHealth;
        before = now;
        return shown;
    }
}
