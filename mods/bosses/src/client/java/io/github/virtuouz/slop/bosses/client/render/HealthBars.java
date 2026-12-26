package io.github.virtuouz.slop.bosses.client.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Keeps the bars over several heads from covering each other for the viewer. */
final class HealthBars {
    // Free room between two, as a share of a bar's height.
    private static final double GAP = 0.4;
    // One begins to make way this share of its width before the two meet, so that it glides.
    private static final double EARLY = 0.35;

    private HealthBars() {}

    /**
     * One bar as the viewer has it, in blocks.
     *
     * @param x to the right of the middle of the view, and {@code y} over it, at {@code depth}
     */
    record Bar(double x, double y, double depth, double width, double height) {}

    /**
     * How far each has to go up, in blocks. The first stays, and each other makes way for those
     * before.
     */
    static double[] lifts(List<Bar> bars) {
        double[] lifts = new double[bars.size()];
        // Those that have their place, as they are seen: each length divided by the depth.
        List<Bar> placed = new ArrayList<>();
        for (int i = 0; i < lifts.length; i++) {
            Bar bar = bars.get(i);
            if (bar.depth <= 0.1) {
                continue;
            }
            double x = bar.x / bar.depth;
            double wide = bar.width / bar.depth;
            double high = bar.height / bar.depth;
            double y = bar.y / bar.depth;
            // From the lowest up, so that it never comes back down onto one it has passed.
            placed.sort(Comparator.comparingDouble(Bar::y));
            for (Bar other : placed) {
                double apart = Math.abs(x - other.x) - (wide + other.width) / 2;
                double near = 1 - Math.max(0, apart) / (EARLY * wide);
                double need = (high + other.height) / 2 * (1 + GAP);
                if (near > 0 && Math.abs(y - other.y) < need) {
                    y += (other.y + need - y) * near;
                }
            }
            lifts[i] = y * bar.depth - bar.y;
            placed.add(new Bar(x, y, 1, wide, high));
        }
        return lifts;
    }
}
