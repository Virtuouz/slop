package io.github.virtuouz.slop.combat.impl.pose;

/**
 * When in an attack its keys are, see {@link Track}. A heavier or slower weapon hits later: it is
 * gathered for longer and led around for longer. The strike itself and what follows through are as
 * fast with every weapon.
 */
public final class Strike {
    /** How long the strike lasts at most, from wound up to the hit, in ticks. */
    public static final double TICKS = 3;

    // Until this key the weapon flies on after its hit, for so many ticks.
    static final double CAUGHT = 1.3;
    private static final double THROUGH = 3.2;

    private Strike() {}

    /** How many ticks of a swing are left to wind up before it strikes. */
    public static double windUp(double hit) {
        return Math.max(0, hit - TICKS);
    }

    /**
     * How many ticks after the swing's start a key is.
     *
     * @param at the key's time
     * @param press how long before the swing its first key is
     * @param hit when it hits, in ticks
     * @param length how long it takes, in ticks
     */
    public static double tick(double at, double press, double hit, double length) {
        double windUp = windUp(hit);
        if (at < Track.START) {
            return windUp + at * (windUp + press);
        }
        if (at < Track.HIT) {
            return windUp + at * (hit - windUp);
        }
        double through = Math.min(THROUGH, 0.3 * (length - hit));
        if (at < CAUGHT) {
            return hit + through * (at - Track.HIT) / (CAUGHT - Track.HIT);
        }
        double back = length - hit - through;
        return hit + through + back * (at - CAUGHT) / (Track.END - CAUGHT);
    }
}
