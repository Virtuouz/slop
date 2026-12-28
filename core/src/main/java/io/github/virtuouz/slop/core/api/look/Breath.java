package io.github.virtuouz.slop.core.api.look;

/** How coal glows: in quickly, out slowly, and no two breaths alike. It never blinks. */
public final class Breath {
    // Of different length, so that they meet again only after three minutes.
    private static final double BREATH = 3640;
    private static final double DRIFT = 4970;
    private static final double IN = 0.36;

    private Breath() {}

    /**
     * How hot it is, from 0 to 1.
     *
     * @param now milliseconds
     * @param later how much later than others this ember breathes, 1 is a whole breath
     */
    public static float at(double now, double later) {
        double part = part(now / BREATH - later);
        double breath =
                part < IN
                        ? 0.5 - 0.5 * Math.cos(part / IN * Math.PI)
                        : 0.5 + 0.5 * Math.cos((part - IN) / (1 - IN) * Math.PI);
        double drift = 0.5 + 0.5 * Math.sin(part(now / DRIFT + later * 2.3) * 2 * Math.PI);
        return (float) (0.72 * breath + 0.28 * drift);
    }

    private static double part(double turns) {
        return turns - Math.floor(turns);
    }
}
