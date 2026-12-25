package io.github.virtuouz.slop.combat.impl.pose;

/**
 * How the ticks of a swing become the time of its drawn movement, see {@link Track}. A heavier or
 * slower weapon hits later: it is wound up for longer and caught for longer. The strike itself and
 * what follows through are as fast with every weapon.
 */
public final class Strike {
    /** How long the strike lasts at most, from wound up to the hit, in ticks. */
    public static final double TICKS = 3;

    /** Until when the weapon flies on after its hit. From then on it is caught and brought back. */
    public static final double CAUGHT = 1.3;

    private static final double THROUGH = 3.2;

    private Strike() {}

    /** How many ticks of a swing are left to wind up before it strikes. */
    public static double windUp(double hit) {
        return Math.max(0, hit - TICKS);
    }

    /**
     * @param ticks how long ago the swing began
     * @param from how far the weapon was wound up when it did, {@link Track#PRESSED} to {@link
     *     Track#START}
     * @param hit when it hits, in ticks
     * @param length how long it takes, in ticks
     */
    public static double time(double ticks, double from, double hit, double length) {
        double windUp = windUp(hit);
        if (ticks < windUp) {
            return from + (Track.START - from) * ticks / windUp;
        }
        if (ticks < hit) {
            return (ticks - windUp) / (hit - windUp);
        }
        double through = Math.max(1.0E-3, Math.min(THROUGH, 0.3 * (length - hit)));
        double after = ticks - hit;
        if (after < through) {
            return Track.HIT + (CAUGHT - Track.HIT) * after / through;
        }
        double back = Math.max(1.0E-3, length - hit - through);
        return Math.min(Track.END, CAUGHT + (Track.END - CAUGHT) * (after - through) / back);
    }
}
