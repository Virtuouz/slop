package io.github.virtuouz.slop.magic.impl.trace;

import java.util.ArrayList;
import java.util.List;

/** A line as places at even distances along it. Never changed once made. */
public final class Course {
    private static final int CURVE_STEPS = 24;

    private final double[] x;
    private final double[] y;
    private final double length;

    private Course(double[] x, double[] y, double length) {
        this.x = x;
        this.y = y;
        this.length = length;
    }

    /**
     * Places along the straight lines between these corners.
     *
     * @param step how far apart the places are at most
     */
    public static Course straight(double[] cornersX, double[] cornersY, double step) {
        double length = 0;
        for (int i = 1; i < cornersX.length; i++) {
            length += distance(cornersX, cornersY, i - 1, i);
        }
        int steps = Math.max(1, (int) Math.ceil(length / step));
        double[] x = new double[steps + 1];
        double[] y = new double[steps + 1];
        x[0] = cornersX[0];
        y[0] = cornersY[0];
        int placed = 1;
        double done = 0;
        for (int i = 1; i < cornersX.length; i++) {
            double part = distance(cornersX, cornersY, i - 1, i);
            while (placed < steps && length * placed / steps <= done + part && part > 0) {
                double share = (length * placed / steps - done) / part;
                x[placed] = cornersX[i - 1] + (cornersX[i] - cornersX[i - 1]) * share;
                y[placed] = cornersY[i - 1] + (cornersY[i] - cornersY[i - 1]) * share;
                placed++;
            }
            done += part;
        }
        // The end itself, and what rounding left out right before it.
        for (; placed <= steps; placed++) {
            x[placed] = cornersX[cornersX.length - 1];
            y[placed] = cornersY[cornersY.length - 1];
        }
        return new Course(x, y, length);
    }

    /** The same along a curve that goes through all corners. */
    public static Course curved(double[] cornersX, double[] cornersY, double step) {
        int last = cornersX.length - 1;
        double[] x = new double[last * CURVE_STEPS + 1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            int part = Math.min(i / CURVE_STEPS, last - 1);
            double share = (double) (i - part * CURVE_STEPS) / CURVE_STEPS;
            x[i] = curve(cornersX, part, share);
            y[i] = curve(cornersY, part, share);
        }
        return straight(x, y, step);
    }

    // Catmull-Rom.
    private static double curve(double[] at, int part, double t) {
        double before = at[Math.max(part - 1, 0)];
        double from = at[part];
        double to = at[part + 1];
        double after = at[Math.min(part + 2, at.length - 1)];
        return 0.5
                * (2 * from
                        + (to - before) * t
                        + (2 * before - 5 * from + 4 * to - after) * t * t
                        + (3 * from - before - 3 * to + after) * t * t * t);
    }

    public static Course of(List<TracePoint> trace, double step) {
        double[] x = trace.stream().mapToDouble(TracePoint::x).toArray();
        double[] y = trace.stream().mapToDouble(TracePoint::y).toArray();
        return straight(x, y, step);
    }

    /** Fit the ink to the guide without rotating it or stretching one axis alone. */
    Course fit(List<TracePoint> trace, double step) {
        double[] inkX = trace.stream().mapToDouble(TracePoint::x).toArray();
        double[] inkY = trace.stream().mapToDouble(TracePoint::y).toArray();
        Bounds horizontal = bounds(inkX);
        Bounds vertical = bounds(inkY);
        Bounds targetX = bounds(x);
        Bounds targetY = bounds(y);
        double span = Math.max(horizontal.span(), vertical.span());
        double size = Math.max(targetX.span(), targetY.span());
        double scale = span == 0 ? 1 : size / span;
        // Open strokes have a fixed first point. Loops have no privileged corner.
        double dx =
                closed() ? targetX.center() - horizontal.center() * scale : x[0] - inkX[0] * scale;
        double dy =
                closed() ? targetY.center() - vertical.center() * scale : y[0] - inkY[0] * scale;
        for (int i = 0; i < inkX.length; i++) {
            inkX[i] = dx + inkX[i] * scale;
            inkY[i] = dy + inkY[i] * scale;
        }
        return straight(inkX, inkY, step);
    }

    private record Bounds(double center, double span) {}

    private static Bounds bounds(double[] values) {
        double low = values[0];
        double high = low;
        for (double value : values) {
            low = Math.min(low, value);
            high = Math.max(high, value);
        }
        return new Bounds((low + high) / 2, high - low);
    }

    /** Average nearby samples to remove short hand tremors. */
    Course steadied() {
        double[] a = new double[size()];
        double[] b = new double[size()];
        for (int i = 0; i < size(); i++) {
            int first = Math.max(0, i - 4);
            int last = Math.min(size() - 1, i + 4);
            for (int j = first; j <= last; j++) {
                a[i] += x[j];
                b[i] += y[j];
            }
            a[i] /= last - first + 1;
            b[i] /= last - first + 1;
        }
        return new Course(a, b, length);
    }

    boolean closed() {
        return distance(size() - 1, x[0], y[0]) < 1e-6;
    }

    /** On a loop, use the whole stroke to tell the two visits to a crossing apart. */
    Course startingWith(Course drawn) {
        int n = size() - 1;
        if (!closed()) {
            return this;
        }
        double best = Double.POSITIVE_INFINITY;
        int start = 0;
        for (int offset = 0; offset < n; offset++) {
            double sum = 0;
            for (int i = 0; i < n; i++) {
                int j = (int) Math.round((double) i * (drawn.size() - 1) / n);
                sum += distance((i + offset) % n, drawn.x(j), drawn.y(j));
            }
            if (sum < best) {
                best = sum;
                start = offset;
            }
        }
        double[] shiftedX = new double[size()];
        double[] shiftedY = new double[size()];
        for (int i = 0; i <= n; i++) {
            shiftedX[i] = x[(i + start) % n];
            shiftedY[i] = y[(i + start) % n];
        }
        return new Course(shiftedX, shiftedY, length);
    }

    private static double distance(double[] x, double[] y, int from, int to) {
        return Math.hypot(x[to] - x[from], y[to] - y[from]);
    }

    public int size() {
        return x.length;
    }

    public double x(int place) {
        return x[place];
    }

    public double y(int place) {
        return y[place];
    }

    public double length() {
        return length;
    }

    /** How far this place is from another. */
    public double distance(int place, double toX, double toY) {
        double right = x[place] - toX;
        double down = y[place] - toY;
        // The judge asks this a hundred thousand times, and hypot is slow.
        return Math.sqrt(right * right + down * down);
    }

    /** How far this is from the line, wherever it is nearest. */
    public double nearest(double toX, double toY) {
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < size(); i++) {
            nearest = Math.min(nearest, distance(i, toX, toY));
        }
        return nearest;
    }

    /** As a trace drawn at an even pace, such as for tests. */
    public List<TracePoint> traced(int milliseconds) {
        List<TracePoint> points = new ArrayList<>();
        for (int i = 0; i < size(); i++) {
            points.add(new TracePoint((float) x[i], (float) y[i], milliseconds * i / (size() - 1)));
        }
        return points;
    }
}
