package io.github.virtuouz.slop.bosses.hole;

/**
 * How light moves round a black hole that doesn't turn (Schwarzschild), worked out once. Lengths
 * are in radii of its horizon. A ray is given by its impact parameter {@code b}: how far past the
 * middle it would go if nothing bent it. It stays in one plane, and {@code u(psi)} is one over its
 * distance from the middle after it has swept the angle {@code psi} coming in from far away.
 */
public final class Lens {
    /** Rays with a smaller impact parameter fall in. It is also how large the dark sphere looks. */
    public static final double SHADOW = 1.5 * Math.sqrt(3);

    /** The value of {@code u} once a ray has fallen in. */
    public static final float FALLEN = 2;

    /** The value of {@code u} once a ray has left again. */
    public static final float GONE = -1;

    // Beyond this the bending is slight enough for a formula.
    private static final double FAR = 30;
    private static final int ROWS = 2048;
    private static final int STEPS = 384;
    private static final double MAX_ANGLE = 3 * Math.PI;
    private static final double STEP = MAX_ANGLE / STEPS;
    private static final int FINER = 6;

    private static final Lens INSTANCE = new Lens();

    private final float[] table = new float[ROWS * (STEPS + 1)];
    // How many samples of a row, from the start, only come nearer.
    private final int[] inward = new int[ROWS];

    public static Lens get() {
        return INSTANCE;
    }

    private Lens() {
        for (int row = 0; row < ROWS; row++) {
            trace(row, (row + 0.5) * FAR / ROWS);
        }
    }

    // u'' = 1.5 u^2 - u, from u = 0 with u' = 1/b.
    private void trace(int row, double b) {
        double u = 0;
        double slope = 1 / b;
        double h = STEP / FINER;
        int at = row * (STEPS + 1);
        boolean coming = true;
        float end = Float.NaN;
        inward[row] = 1;
        for (int i = 1; i <= STEPS; i++) {
            for (int j = 0; j < FINER && Float.isNaN(end); j++) {
                double k1 = slope;
                double l1 = bend(u);
                double k2 = slope + h / 2 * l1;
                double l2 = bend(u + h / 2 * k1);
                double k3 = slope + h / 2 * l2;
                double l3 = bend(u + h / 2 * k2);
                double k4 = slope + h * l3;
                double l4 = bend(u + h * k3);
                u += h / 6 * (k1 + 2 * k2 + 2 * k3 + k4);
                slope += h / 6 * (l1 + 2 * l2 + 2 * l3 + l4);
                if (u >= 1) {
                    end = FALLEN;
                } else if (u <= 0) {
                    end = GONE;
                }
            }
            float value = Float.isNaN(end) ? (float) u : end;
            coming &= value > table[at + i - 1];
            table[at + i] = value;
            if (coming) {
                inward[row] = i + 1;
            }
        }
    }

    private static double bend(double u) {
        return 1.5 * u * u - u;
    }

    /** {@code u} after the angle {@code psi}, {@link #FALLEN} or {@link #GONE}. */
    public float u(double b, double psi) {
        if (psi <= 0) {
            return GONE;
        }
        if (b >= FAR) {
            double turn = 1 - Math.cos(psi);
            double u = Math.sin(psi) / b + turn * turn / (2 * b * b);
            return psi < 4 && u > 0 ? (float) u : GONE;
        }
        double at = psi / STEP;
        int i = (int) at;
        int row = row(b);
        if (i >= STEPS) {
            float last = table[row * (STEPS + 1) + STEPS];
            return last == FALLEN ? FALLEN : GONE;
        }
        int index = row * (STEPS + 1) + i;
        float from = table[index];
        float to = table[index + 1];
        if (to == FALLEN || to == GONE) {
            return at - i < 0.5 ? from : to;
        }
        return (float) (from + (to - from) * (at - i));
    }

    /** The angle a ray has swept when it first is this near: {@code u} rises to the value. */
    public double angleAt(double b, double u) {
        if (b >= FAR) {
            return Math.asin(Math.min(1, b * u));
        }
        int row = row(b) * (STEPS + 1);
        int low = 0;
        int high = inward[row / (STEPS + 1)] - 1;
        if (table[row + high] <= u) {
            return high * STEP;
        }
        while (high - low > 1) {
            int middle = (low + high) >>> 1;
            if (table[row + middle] < u) {
                low = middle;
            } else {
                high = middle;
            }
        }
        double from = table[row + low];
        double to = Math.min(table[row + high], 1);
        return (low + Math.clamp((u - from) / (to - from), 0, 1)) * STEP;
    }

    private static int row(double b) {
        return Math.clamp((int) (b / FAR * ROWS), 0, ROWS - 1);
    }
}
