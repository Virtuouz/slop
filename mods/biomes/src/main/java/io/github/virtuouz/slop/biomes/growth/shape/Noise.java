package io.github.virtuouz.slop.biomes.growth.shape;

/** Smooth noise, evenly spread from 0 to 1, so that a share of the land is a limit on its value. */
public final class Noise {
    private final long seed;

    public Noise(long seed) {
        this.seed = seed;
    }

    /** At whole numbers and between them. Things of about one step in size. */
    public double at(double x, double y, double z) {
        double fx = Math.floor(x);
        double fy = Math.floor(y);
        double fz = Math.floor(z);
        double u = ease(x - fx);
        double v = ease(y - fy);
        double w = ease(z - fz);
        double sum = 0;
        for (int i = 0; i < 8; i++) {
            double part =
                    ((i & 1) == 0 ? 1 - u : u)
                            * ((i & 2) == 0 ? 1 - v : v)
                            * ((i & 4) == 0 ? 1 - w : w);
            if (part > 0) {
                sum +=
                        part
                                * corner(
                                        (long) fx + (i & 1),
                                        (long) fy + (i >> 1 & 1),
                                        (long) fz + (i >> 2));
            }
        }
        return even(sum);
    }

    /** On a map, with some smaller waves in it. */
    public double at(double x, double z) {
        return even(0.7 * plain(x, z) + 0.3 * plain(x * 2.3 + 71.7, z * 2.3 - 31.1));
    }

    private double plain(double x, double z) {
        double fx = Math.floor(x);
        double fz = Math.floor(z);
        double u = ease(x - fx);
        double w = ease(z - fz);
        long i = (long) fx;
        long k = (long) fz;
        double north = corner(i, 0, k) * (1 - u) + corner(i + 1, 0, k) * u;
        double south = corner(i, 0, k + 1) * (1 - u) + corner(i + 1, 0, k + 1) * u;
        return north * (1 - w) + south * w;
    }

    private double corner(long x, long y, long z) {
        return Dice.fraction(Dice.mix(seed ^ x * 0x2545F4914F6CDD1DL, y, z));
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Between corners the middle values are the most common. This makes all about as common. */
    private static double even(double value) {
        double t = Math.clamp((value - 0.5) * 1.55 + 0.5, 0, 1);
        return ease(t);
    }
}
