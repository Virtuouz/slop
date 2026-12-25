package io.github.virtuouz.slop.weapons.api.score;

import io.github.virtuouz.slop.core.api.gear.score.Checks;
import java.util.List;

/**
 * The budget of each score, in straight lines between the points. One power point is one damage per
 * second of a plain sword. Both score and budget rise from point to point, so it works backwards
 * too.
 */
public record PowerCurve(List<Point> points) {
    public record Point(double score, double budget) {}

    /** Runs through vanilla's swords and the targets of tiers II, III and V. */
    public static final PowerCurve DEFAULT =
            new PowerCurve(
                    List.of(
                            new Point(0, 8),
                            new Point(0.1, 9.6),
                            new Point(0.3, 11.2),
                            new Point(0.5, 12.8),
                            new Point(0.7, 16),
                            new Point(0.9, 19.2),
                            new Point(1, 20.8)));

    public PowerCurve {
        points = List.copyOf(points);
        if (points.size() < 2 || points.getFirst().score() != 0 || points.getLast().score() != 1) {
            throw new IllegalArgumentException("points: must run from score 0 to score 1");
        }
        Point last = null;
        for (Point point : points) {
            Checks.notNegative("points.score", point.score());
            Checks.notNegative("points.budget", point.budget());
            if (last != null
                    && (point.score() <= last.score() || point.budget() <= last.budget())) {
                throw new IllegalArgumentException(
                        "points: score and budget must both rise, but don't at " + point);
            }
            last = point;
        }
    }

    /** A score outside 0 to 1 counts as the nearer end. */
    public double budget(double score) {
        int i = 1;
        while (i < points.size() - 1 && score > points.get(i).score()) {
            i++;
        }
        Point a = points.get(i - 1);
        Point b = points.get(i);
        double t = Math.clamp((score - a.score()) / (b.score() - a.score()), 0, 1);
        return a.budget() + t * (b.budget() - a.budget());
    }

    /** The opposite of {@link #budget}. A budget outside the curve gives 0 or 1. */
    public double score(double budget) {
        int i = 1;
        while (i < points.size() - 1 && budget > points.get(i).budget()) {
            i++;
        }
        Point a = points.get(i - 1);
        Point b = points.get(i);
        double t = Math.clamp((budget - a.budget()) / (b.budget() - a.budget()), 0, 1);
        return a.score() + t * (b.score() - a.score());
    }
}
