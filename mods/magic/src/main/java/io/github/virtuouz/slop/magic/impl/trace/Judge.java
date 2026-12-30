package io.github.virtuouz.slop.magic.impl.trace;

import java.util.Arrays;
import java.util.List;

/**
 * Says how well a trace follows its sigil. Trace and sigil are laid against each other from start
 * to end, never backwards, so that they fit as closely as possible (dynamic time warping). How far
 * apart they then are decides: on the whole, which forgives a shaking hand, and where they fit
 * worst, which shows a part left out or added.
 *
 * <p>A scribble comes near every part of a sigil, but not in the sigil's order. Knows nothing of
 * the game, so that the server, the player's game and tests all judge alike.
 */
public final class Judge {
    /** More points than this are refused. */
    public static final int MOST_POINTS = 384;

    /** How far apart the compared places are. */
    static final double STEP = 0.05;

    /** Twice the sigil's length is a badly shaking hand, much more is a scribble. */
    private static final double LONGEST = 3;

    private static final double SHORTEST = 0.5;

    /** The end may be missed by this much, at a tolerance of 1. */
    private static final double END = 0.3;

    /** The share of places that may be farther off than the worst distance: a single slip. */
    private static final double SLIP = 0.05;

    /** Halves of the square in a second. The fastest hands reach half of it. */
    private static final double FASTEST = 40;

    private static final byte BOTH = 0;
    private static final byte TRACE = 1;
    private static final byte SIGIL = 2;

    private Judge() {}

    public static Verdict judge(Sigil sigil, List<TracePoint> trace, Rules rules) {
        if (nonsense(trace)) {
            return Verdict.failed(Verdict.Reason.NONSENSE);
        }
        Course wanted = sigil.course();
        double seconds = trace.getLast().time() / 1000.0;
        // Preserve the grade of a shaky hand on the guide. Extremes distort a bounding box.
        Course drawn = Course.of(trace, STEP);
        Verdict guided = grade(wanted, drawn, seconds, rules);
        if (guided.passed() || seconds < drawn.length() / FASTEST) {
            return guided;
        }
        Course fitted = wanted.fit(trace, STEP);
        Verdict freehand = grade(wanted.startingWith(fitted), fitted, seconds, rules);
        if (freehand.passed()) {
            return freehand;
        }
        if (drawn.length() > wanted.length() && drawn.length() <= wanted.length() * LONGEST) {
            Verdict steady = grade(wanted, drawn.steadied(), seconds, rules);
            if (steady.passed()) {
                return new Verdict(
                        Grade.ROUGH, Verdict.Reason.NONE, steady.average(), steady.worst());
            }
        }
        return guided;
    }

    private static Verdict grade(Course wanted, Course drawn, double seconds, Rules rules) {
        if (drawn.length() < wanted.length() * SHORTEST) {
            return Verdict.failed(Verdict.Reason.UNFINISHED);
        }
        if (drawn.length() > wanted.length() * LONGEST) {
            return Verdict.failed(Verdict.Reason.STRAYED);
        }
        double end = END * rules.tolerance();
        int last = drawn.size() - 1;
        if (wanted.distance(0, drawn.x(0), drawn.y(0)) > end) {
            return Verdict.failed(Verdict.Reason.STRAYED);
        }
        if (wanted.distance(wanted.size() - 1, drawn.x(last), drawn.y(last)) > end) {
            return Verdict.failed(Verdict.Reason.UNFINISHED);
        }
        if (seconds < drawn.length() / FASTEST) {
            return Verdict.failed(Verdict.Reason.TOO_FAST);
        }
        double[] apart = compare(drawn, wanted);
        double average =
                Math.sqrt(Arrays.stream(apart).map(d -> d * d).sum() / Math.max(1, apart.length));
        Arrays.sort(apart);
        double worst = apart[(int) ((1 - SLIP) * (apart.length - 1))];
        Grade grade = rules.grade(average, worst);
        // Taking one's time costs the last bit of strength, never the spell.
        if (grade == Grade.FLAWLESS && seconds > wanted.length() * rules.flawlessPace()) {
            grade = Grade.CLEAN;
        }
        return new Verdict(
                grade,
                grade == Grade.FAILED ? Verdict.Reason.STRAYED : Verdict.Reason.NONE,
                average,
                worst);
    }

    private static boolean nonsense(List<TracePoint> trace) {
        if (trace.size() < 2 || trace.size() > MOST_POINTS) {
            return true;
        }
        int before = 0;
        for (TracePoint point : trace) {
            // Written so that what is no number fails too.
            if (!(Math.abs(point.x()) <= TracePoint.FARTHEST
                            && Math.abs(point.y()) <= TracePoint.FARTHEST)
                    || point.time() < before) {
                return true;
            }
            before = point.time();
        }
        return false;
    }

    /** How far apart the lines are at each step of the closest fit. */
    private static double[] compare(Course drawn, Course wanted) {
        int rows = drawn.size();
        int columns = wanted.size();
        byte[] from = new byte[rows * columns];
        double[] above = new double[columns];
        double[] row = new double[columns];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < columns; j++) {
                double both = i > 0 && j > 0 ? above[j - 1] : Double.POSITIVE_INFINITY;
                double trace = i > 0 ? above[j] : Double.POSITIVE_INFINITY;
                double sigil = j > 0 ? row[j - 1] : Double.POSITIVE_INFINITY;
                double best = Math.min(both, Math.min(trace, sigil));
                from[i * columns + j] = best == both ? BOTH : best == trace ? TRACE : SIGIL;
                double apart = wanted.distance(j, drawn.x(i), drawn.y(i));
                row[j] = apart * apart + (i == 0 && j == 0 ? 0 : best);
            }
            double[] reused = above;
            above = row;
            row = reused;
        }
        double[] apart = new double[rows + columns];
        int steps = 0;
        int i = rows - 1;
        int j = columns - 1;
        while (true) {
            apart[steps++] = wanted.distance(j, drawn.x(i), drawn.y(i));
            if (i == 0 && j == 0) {
                return Arrays.copyOf(apart, steps);
            }
            byte step = from[i * columns + j];
            if (step != SIGIL) {
                i--;
            }
            if (step != TRACE) {
                j--;
            }
        }
    }
}
