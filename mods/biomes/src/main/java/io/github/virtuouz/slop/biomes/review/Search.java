package io.github.virtuouz.slop.biomes.review;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import org.jetbrains.annotations.Nullable;

/** Looks for the nearest of something on the flat, ring by ring around a point. */
public final class Search {
    /** How much farther each ring reaches, in steps. */
    private static final int BAND = 16;

    private Search() {}

    /** A point, in blocks. */
    public record Point(int x, int z) {
        public double distance(int fromX, int fromZ) {
            return Math.hypot(x - fromX, z - fromZ);
        }
    }

    /** What is looked for. Asked from several threads at once. */
    public interface Is {
        boolean at(int x, int z);
    }

    /**
     * The nearest of all points {@code step} blocks apart, counted from {@code x} and {@code z}.
     * The answer doesn't depend on the number of threads.
     *
     * @param within how far away it may be, in blocks
     * @param goOn false to give up, such as when the server stops
     * @return null if there is none so near
     */
    public static @Nullable Point nearest(
            Is is, int x, int z, int within, int step, BooleanSupplier goOn) {
        int rings = within / step;
        Point best = null;
        double away = Double.MAX_VALUE;
        for (int from = 0; from <= rings && goOn.getAsBoolean(); from += BAND) {
            int to = Math.min(rings, from + BAND - 1);
            for (Point point : ring(is, x, z, from, to, step)) {
                double distance = point.distance(x, z);
                if (distance < away && distance <= within) {
                    away = distance;
                    best = point;
                }
            }
            // Everything outside this ring is farther than its side.
            if (away <= (double) to * step) {
                break;
            }
        }
        return best;
    }

    /** What there is in the squares from {@code from} to {@code to} steps out, row by row. */
    private static List<Point> ring(Is is, int x, int z, int from, int to, int step) {
        return IntStream.rangeClosed(-to, to)
                .parallel()
                .mapToObj(row -> {
                    List<Point> found = new ArrayList<>();
                    for (int column = -to; column <= to; column++) {
                        // Skips the inside, which earlier rings have seen.
                        if (Math.abs(row) < from && column == -from + 1) {
                            column = from;
                        }
                        if (is.at(x + column * step, z + row * step)) {
                            found.add(new Point(x + column * step, z + row * step));
                        }
                    }
                    return found;
                })
                .flatMap(List::stream)
                .toList();
    }
}
