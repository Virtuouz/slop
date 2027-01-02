package io.github.virtuouz.slop.combat.impl.clip;

/**
 * What a weapon hits holds it for a moment. Only the picture falls behind and catches up again: the
 * run and the server's times go on as they are. Times are in ticks.
 */
public final class Halt {
    // How long it stands, and when it has caught up. Later, the next blow might already strike.
    public static final double STANDS = 0.58;
    private static final double OVER = 4;

    /**
     * @param base how far the picture was behind as it began
     */
    private record Stop(double from, double stands, double base, boolean measured) {
        double behind(double time) {
            double since = time - from;
            if (since >= OVER) {
                return 0;
            }
            if (since <= stands) return base + since;
            if (!measured)
                return (base + stands)
                        * io.github.virtuouz.slop.combat.impl.pose.Leftover.place(
                                (since - stands) / (OVER - stands));
            // Hermite delay starts at unit slope (the picture is still) and
            // reaches zero at zero slope. The picture never leads the simulation.
            double length = OVER - stands;
            double u = (since - stands) / length;
            return (1 - u) * (1 - u) * ((base + stands) * (1 + 2 * u) + length * u);
        }
    }

    private static final Stop NONE = new Stop(Double.NEGATIVE_INFINITY, 0, 0, false);

    private Stop last = NONE;
    // A stop may be known a moment ahead. Until then this one still counts.
    private Stop before = NONE;

    /**
     * @param amount 0 not at all, 1 fully
     */
    public void bite(double now, double amount) {
        hold(now, STANDS * Math.clamp(amount, 0.0, 1.0), false);
    }

    /** The requested stand ends before the four-tick catch-up deadline. */
    public void hold(double now, double stands) {
        hold(now, stands, true);
    }

    private void hold(double now, double stands, boolean measured) {
        if (stands <= 0 || now - last.from < last.stands) {
            // The same blow hit a second one. Another stop on top of the first would jerk.
            return;
        }
        double base = behind(now);
        before = last;
        last = new Stop(now, stands, base, measured);
    }

    /** How far the picture is behind at a time. */
    public double behind(double time) {
        return (time < last.from ? before : last).behind(time);
    }
}
