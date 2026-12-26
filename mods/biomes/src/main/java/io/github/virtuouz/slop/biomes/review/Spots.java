package io.github.virtuouz.slop.biomes.review;

import io.github.virtuouz.slop.biomes.review.Search.Point;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Where to look at one land from: its middle and its border. The same land always gives the same
 * spots.
 */
public final class Spots {
    /** How far apart the points are that the land is measured with, in blocks. */
    private static final int STEP = 16;

    /** Points from the start to the edge of what is measured. */
    private static final int REACH = 48;

    private static final int SIDE = 2 * REACH + 1;

    private Spots() {}

    /**
     * @param middle the point farthest from the border
     * @param edge the land's last point on the shortest way from the middle out, or null if none of
     *     the measured land has a border
     */
    public record Land(Point middle, @Nullable Point edge) {}

    /**
     * Measures the land that {@code start} is in, up to {@value #REACH} points from it.
     *
     * @param is whether the land is at a point, true for {@code start}
     */
    public static Land of(Search.Is is, Point start) {
        boolean[] in = new boolean[SIDE * SIDE];
        boolean[] asked = new boolean[SIDE * SIDE];
        List<Integer> land = new ArrayList<>();
        List<Integer> outside = new ArrayList<>();
        ArrayDeque<Integer> next = new ArrayDeque<>();
        int first = REACH * SIDE + REACH;
        next.add(first);
        asked[first] = true;
        while (!next.isEmpty()) {
            int cell = next.remove();
            Point point = point(start, cell);
            if (!is.at(point.x(), point.z())) {
                outside.add(cell);
                continue;
            }
            in[cell] = true;
            land.add(cell);
            for (int side : new int[] {-1, 1, -SIDE, SIDE}) {
                int other = cell + side;
                boolean wraps = Math.abs(side) == 1 && other / SIDE != cell / SIDE;
                if (other >= 0 && other < in.length && !wraps && !asked[other]) {
                    asked[other] = true;
                    next.add(other);
                }
            }
        }
        int middle = first;
        double deepest = -1;
        for (int cell : land) {
            // What is beyond the measured square counts as not this land.
            double depth =
                    Math.min(
                            Math.min(cell % SIDE, SIDE - 1 - cell % SIDE),
                            Math.min(cell / SIDE, SIDE - 1 - cell / SIDE));
            for (int out : outside) {
                depth = Math.min(depth, away(cell, out));
            }
            // Of equally deep ones the first, which is the nearest to the start.
            if (depth > deepest) {
                deepest = depth;
                middle = cell;
            }
        }
        if (outside.isEmpty()) {
            return new Land(point(start, middle), null);
        }
        int beyond = outside.getFirst();
        for (int out : outside) {
            if (away(middle, out) < away(middle, beyond)) {
                beyond = out;
            }
        }
        int edge = beyond;
        for (int side : new int[] {-1, 1, -SIDE, SIDE}) {
            int other = beyond + side;
            if (other >= 0 && other < in.length && in[other]) {
                if (!in[edge] || away(middle, other) < away(middle, edge)) {
                    edge = other;
                }
            }
        }
        return new Land(point(start, middle), point(start, edge));
    }

    private static Point point(Point start, int cell) {
        return new Point(
                start.x() + (cell % SIDE - REACH) * STEP, start.z() + (cell / SIDE - REACH) * STEP);
    }

    private static double away(int a, int b) {
        return Math.hypot(a % SIDE - b % SIDE, a / SIDE - b / SIDE);
    }
}
