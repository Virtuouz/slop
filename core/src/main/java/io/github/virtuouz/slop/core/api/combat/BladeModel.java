package io.github.virtuouz.slop.core.api.combat;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.IntPredicate;
import net.minecraft.resources.ResourceLocation;

/** A held item model that tells a pose where its grip, tip and curved back really are. */
public interface BladeModel {
    /** Distances in widths of the item picture. The grip is relative to its center, y up. */
    record Outline(float gripX, float gripY, float length, List<Point> back) {}

    /** From the grip toward the tip, and across toward the blunt side. */
    record Point(float along, float across) {}

    Optional<Outline> outline();

    /** Two points on the striking edge in the model picture, relative to its center, y up. */
    record Edge(
            float x,
            float y,
            float tipX,
            float tipY,
            String family,
            int form,
            Optional<ResourceLocation> paint) {
        /** A named weapon may have a picture of its own for the sweep. */
        public Edge painted(Optional<ResourceLocation> texture) {
            return new Edge(x, y, tipX, tipY, family, form, texture);
        }

        /** Farthest tip and the leading pixel halfway there, measured on diagonals. */
        public static Optional<Edge> of(
                int n, double gripX, double gripY, String family, int form, IntPredicate pixel) {
            int[] front = new int[2 * n + 1];
            Arrays.fill(front, Integer.MIN_VALUE);
            int end = 0;
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    if (pixel.test(y * n + x)) {
                        int u = n + x - y;
                        front[u] = Math.max(front[u], x + y + 2);
                        front[u + 1] = Math.max(front[u + 1], x + y + 1);
                        front[u - 1] = Math.max(front[u - 1], x + y + 1);
                        end = Math.max(end, u + 1);
                    }
                }
            }
            int start = (int) Math.round((gripX + n - gripY + end) / 2);
            while (start < end && front[start] == Integer.MIN_VALUE) {
                start++;
            }
            if (start >= end) {
                return Optional.empty();
            }
            return Optional.of(
                    new BladeModel.Edge(
                            (start + front[start] - 2 * n) / (2F * n),
                            (start - front[start]) / (2F * n),
                            (end + front[end] - 2 * n) / (2F * n),
                            (end - front[end]) / (2F * n),
                            family,
                            form,
                            Optional.empty()));
        }
    }

    default Optional<Edge> edge() {
        return Optional.empty();
    }
}
