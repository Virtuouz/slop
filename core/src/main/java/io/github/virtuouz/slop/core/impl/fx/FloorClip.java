package io.github.virtuouz.slop.core.impl.fx;

import java.util.ArrayList;
import java.util.List;

/** Clip a convex patch in world coordinates before rounding relative to the eye. */
public final class FloorClip {
    private FloorClip() {}

    public record Point(double x, double z, float rise, float u, float v, float alpha) {
        private Point between(Point b, double t) {
            float f = (float) t;
            return new Point(
                    x + t * (b.x - x),
                    z + t * (b.z - z),
                    rise + f * (b.rise - rise),
                    u + f * (b.u - u),
                    v + f * (b.v - v),
                    alpha + f * (b.alpha - alpha));
        }
    }

    public record Rect(double x, double z, double endX, double endZ) {
        public boolean contains(double px, double pz) {
            return px >= x && px < endX && pz >= z && pz < endZ;
        }

        /** The exposed parts when a higher step lies over this one. */
        public void subtract(Rect top, List<Rect> rest) {
            double a = Math.max(x, top.x), b = Math.min(endX, top.endX);
            double c = Math.max(z, top.z), d = Math.min(endZ, top.endZ);
            if (a >= b || c >= d) {
                rest.add(this);
                return;
            }
            if (a > x) rest.add(new Rect(x, z, a, endZ));
            if (b < endX) rest.add(new Rect(b, z, endX, endZ));
            if (c > z) rest.add(new Rect(a, z, b, c));
            if (d < endZ) rest.add(new Rect(a, d, b, endZ));
        }

        public List<Point> clip(List<Point> polygon) {
            polygon = cut(polygon, true, x, 1);
            polygon = cut(polygon, true, endX, -1);
            polygon = cut(polygon, false, z, 1);
            return cut(polygon, false, endZ, -1);
        }
    }

    private static List<Point> cut(List<Point> points, boolean alongX, double edge, int sign) {
        if (points.size() < 3) return List.of();
        List<Point> result = null;
        Point last = points.getLast();
        double before = sign * ((alongX ? last.x : last.z) - edge);
        for (int i = 0; i < points.size(); i++) {
            Point p = points.get(i);
            double now = sign * ((alongX ? p.x : p.z) - edge);
            if (result == null && (now < 0 || before < 0)) {
                result = new ArrayList<>(points.size() + 1);
                for (int j = 0; j < i; j++) result.add(points.get(j));
            }
            if (before * now < 0) result.add(last.between(p, before / (before - now)));
            if (now >= 0 && result != null) result.add(p);
            last = p;
            before = now;
        }
        return result == null ? points : result;
    }
}
