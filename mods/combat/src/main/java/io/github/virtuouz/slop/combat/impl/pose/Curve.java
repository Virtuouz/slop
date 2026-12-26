package io.github.virtuouz.slop.combat.impl.pose;

/**
 * The smoothest way through some points, each at its own time: a cubic spline. Place, speed and the
 * change of speed have no jumps, and it doesn't slow down for a point. It rests at both ends.
 */
public final class Curve {
    private final double[] times;
    private final double[][] points;
    // How fast it goes through each point.
    private final double[][] paces;

    /**
     * @param times from early to late, no two alike
     */
    public Curve(double[] times, double[][] points) {
        this.times = times;
        this.points = points;
        paces = paces(times, points);
    }

    private static double[][] paces(double[] t, double[][] x) {
        int last = t.length - 1;
        int size = x[0].length;
        double[][] paces = new double[t.length][size];
        // Each point's pace follows from its neighbors', so that the change of speed is the same
        // on both sides: solved from the first to the last and back.
        double[] kept = new double[t.length];
        for (int i = 1; i < last; i++) {
            double before = 1 / (t[i] - t[i - 1]);
            double after = 1 / (t[i + 1] - t[i]);
            double whole = 2 * (before + after) - before * kept[i - 1];
            kept[i] = after / whole;
            for (int n = 0; n < size; n++) {
                double pull =
                        3
                                * ((x[i][n] - x[i - 1][n]) * before * before
                                        + (x[i + 1][n] - x[i][n]) * after * after);
                paces[i][n] = (pull - before * paces[i - 1][n]) / whole;
            }
        }
        for (int i = last - 1; i > 0; i--) {
            for (int n = 0; n < size; n++) {
                paces[i][n] -= kept[i] * paces[i + 1][n];
            }
        }
        return paces;
    }

    double first() {
        return times[0];
    }

    double last() {
        return times[times.length - 1];
    }

    /** One of the numbers at one time. */
    public double at(double time, int n) {
        int last = times.length - 1;
        if (last == 0 || time <= times[0]) {
            return points[0][n];
        }
        if (time >= times[last]) {
            return points[last][n];
        }
        int i = 0;
        while (time >= times[i + 1]) {
            i++;
        }
        double h = times[i + 1] - times[i];
        double u = (time - times[i]) / h;
        double v = 1 - u;
        return v * v * (1 + 2 * u) * points[i][n]
                + u * u * (1 + 2 * v) * points[i + 1][n]
                + h * u * v * (v * paces[i][n] - u * paces[i + 1][n]);
    }
}
