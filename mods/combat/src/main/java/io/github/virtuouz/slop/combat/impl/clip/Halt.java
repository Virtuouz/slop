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

    /**
     * @param base how far the picture was behind as it began
     */
    private record Stop(double from, double stands, double base) {
        double behind(double time) {
            double since = time - from;
            if (since >= OVER) {
                return 0;
            }
            return since < stands
                    ? base + since
                    : (base + stands) * Leftover.place((since - stands) / (OVER - stands));
        }
    }

    private static final Stop NONE = new Stop(Double.NEGATIVE_INFINITY, 0, 0);

    private Stop last = NONE;
    // A stop may be known a moment ahead. Until then this one still counts.
    private Stop before = NONE;

    /**
     * @param amount 0 not at all, 1 fully
     */
    public void bite(double now, double amount) {
        double stands = STANDS * Math.clamp(amount, 0.0, 1.0);
        if (stands <= 0 || now - last.from < last.stands) {
            // The same blow hit a second one. Another stop on top of the first would jerk.
            return;
        }
        double base = behind(now);
        before = last;
        last = new Stop(now, stands, base);
    }

    /** How far the picture is behind at a time. */
    public double behind(double time) {
        return (time < last.from ? before : last).behind(time);
    }
}
