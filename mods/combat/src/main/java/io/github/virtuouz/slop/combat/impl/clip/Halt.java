package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.pose.Leftover;

/**
 * What a weapon hits holds it for a moment. Only the picture falls behind and catches up again: the
 * run and the server's times go on as they are. Times are in ticks.
 */
public final class Halt {
    // How long it stands, and when it has caught up. Later, the next blow might already strike.
    private static final double STANDS = 0.58;
    private static final double OVER = 4;

    private double from = Double.NEGATIVE_INFINITY;
    private double stands;

    /**
     * @param amount 0 not at all, 1 fully
     */
    public void bite(double now, double amount) {
        if (now - from < OVER) {
            // The same blow hit a second one. Another stop on top of the first would jerk.
            return;
        }
        from = now;
        stands = STANDS * Math.clamp(amount, 0.0, 1.0);
    }

    /** How far the picture is behind at a time. */
    public double behind(double time) {
        double since = time - from;
        if (stands <= 0 || since <= 0 || since >= OVER) {
            return 0;
        }
        return since < stands ? since : stands * Leftover.place((since - stands) / (OVER - stands));
    }
}
