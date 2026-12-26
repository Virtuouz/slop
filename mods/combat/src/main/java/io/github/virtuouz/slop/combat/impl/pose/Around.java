package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * A direction across a weapon that is chosen for a whole movement at once: at every moment there
 * are some that are bad and some that are good, and it gets from the one to the other as slowly as
 * there is time for.
 */
final class Around {
    static final double STEP = 0.5;
    // The directions to choose from, around the blade.
    static final int SIDES = 48;
    // Nothing turns further than this many of them within a step.
    private static final int FAR = 8;
    // Turning so many degrees a tick is as bad as 1.
    private static final double TURNS = 25;

    private final double from;
    private final Vector3f[] sides;
    private final double[] angles;

    /** What is known of one moment. */
    interface Moment {
        /**
         * @param at where the weapon points
         * @param side the direction that all others are counted from
         * @param bad how bad each direction is, to be filled in
         * @return how much this moment counts where the turning is made smooth, 0 to 1
         */
        double bad(double time, Vector3f at, Vector3f side, double[] bad);
    }

    /**
     * @param first the direction before
     */
    Around(Curve blade, Vector3f first, Moment moment) {
        from = blade.first();
        int count = (int) Math.ceil((blade.last() - from) / STEP) + 1;
        sides = new Vector3f[count];
        double[][] bad = new double[count][SIDES];
        double[] much = new double[count];
        // A side that is carried along with the blade without turning about it, to count from.
        Vector3f side = first;
        for (int i = 0; i < count; i++) {
            double time = from + i * STEP;
            Vector3f at = pointing(blade, time);
            side = Weapon.square(side, at);
            sides[i] = side;
            much[i] = moment.bad(time, at, side, bad[i]);
        }
        angles = smooth(best(bad), much, 1.2 / STEP);
    }

    static double angle(int number) {
        return 2 * Math.PI * number / SIDES;
    }

    static Vector3f turned(Vector3f side, Vector3f blade, double angle) {
        return new Vector3f(side).rotateAxis((float) angle, blade.x, blade.y, blade.z);
    }

    /** The way through all times that is least bad, turning included. */
    private static double[] best(double[][] bad) {
        double[] turning = new double[FAR + 1];
        for (int k = 0; k <= FAR; k++) {
            double degrees = 360.0 * k / SIDES / STEP / TURNS;
            turning[k] = degrees * degrees * STEP;
        }
        int count = bad.length;
        int[][] came = new int[count][SIDES];
        double[] sum = bad[0].clone();
        for (int i = 1; i < count; i++) {
            double[] next = new double[SIDES];
            for (int k = 0; k < SIDES; k++) {
                double least = Double.POSITIVE_INFINITY;
                for (int by = -FAR; by <= FAR; by++) {
                    int m = Math.floorMod(k - by, SIDES);
                    double here = sum[m] + turning[Math.abs(by)];
                    if (here < least) {
                        least = here;
                        came[i][k] = m;
                    }
                }
                next[k] = least + bad[i][k] * STEP;
            }
            sum = next;
        }
        int k = 0;
        for (int m = 1; m < SIDES; m++) {
            k = sum[m] < sum[k] ? m : k;
        }
        double[] angles = new double[count];
        int[] chosen = new int[count];
        for (int i = count - 1; i >= 0; i--) {
            chosen[i] = k;
            k = came[i][k];
        }
        double angle = 2 * Math.PI * chosen[0] / SIDES;
        for (int i = 0; i < count; i++) {
            angle += Math.IEEEremainder(2 * Math.PI * chosen[i] / SIDES - angle, 2 * Math.PI);
            angles[i] = angle;
        }
        return angles;
    }

    private static double[] smooth(double[] raw, double[] much, double wide) {
        double[] smooth = new double[raw.length];
        int far = (int) Math.ceil(3.5 * wide);
        for (int i = 0; i < raw.length; i++) {
            double sum = 0;
            double all = 0;
            for (int k = Math.max(0, i - far); k <= Math.min(raw.length - 1, i + far); k++) {
                double off = (k - i) / wide;
                double counts = (much[k] + 0.15) * Math.exp(-off * off / 2);
                sum += counts * raw[k];
                all += counts;
            }
            smooth[i] = sum / all;
        }
        return smooth;
    }

    static Vector3f pointing(Curve blade, double time) {
        return new Vector3f(
                        (float) blade.at(time, 0),
                        (float) blade.at(time, 1),
                        (float) blade.at(time, 2))
                .normalize();
    }

    int steps() {
        return angles.length;
    }

    double time(int step) {
        return from + step * STEP;
    }

    /** The direction at a step, across where the weapon points then. */
    Vector3f at(int step, Vector3f blade) {
        return turned(sides[step], blade, angles[step]);
    }

    /**
     * The direction at some time.
     *
     * @param blade where the weapon points then
     */
    Vector3f at(double time, Vector3f blade) {
        Vector3f side = new Vector3f();
        double angle =
                blend(
                        time,
                        (step, part) -> {
                            side.fma((float) part, sides[step]);
                            return angles[step];
                        });
        return turned(Weapon.square(side, blade), blade, angle);
    }

    /** What is known of a step, which counts for a part. */
    interface Known {
        double at(int step, double part);
    }

    /** Smoothly over the three nearest steps. */
    double blend(double time, Known known) {
        double at = Math.clamp((time - from) / STEP, 0.0, angles.length - 1.0);
        int i = Math.clamp((int) Math.round(at), 1, angles.length - 2);
        double u = at - i;
        double before = (0.5 - u) * (0.5 - u) / 2;
        double after = (0.5 + u) * (0.5 + u) / 2;
        return before * known.at(i - 1, before)
                + (0.75 - u * u) * known.at(i, 0.75 - u * u)
                + after * known.at(i + 1, after);
    }
}
