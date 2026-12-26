package io.github.virtuouz.slop.magic.impl.trace;

import java.util.ArrayList;
import java.util.List;

/**
 * The pen of a trace. It starts where the sigil starts and is moved by the mouse, without knowing
 * of windows and pixels, so that a trace is the same at every size.
 */
public final class Pen {
    /** At the game's default sensitivity, so many of the mouse's counts are half the square. */
    private static final double COUNTS = 200;

    /** The pen can't get lost farther out than this. */
    private static final double EDGE = 1.6;

    private static final double SPACING = 0.015;

    private final List<TracePoint> points = new ArrayList<>();
    private double spacing = SPACING;
    private double x;
    private double y;
    private double length;
    private int startedAt = -1;
    private int time;

    public Pen(Course sigil) {
        x = sigil.x(0);
        y = sigil.y(0);
        points.add(new TracePoint((float) x, (float) y, 0));
    }

    /**
     * How far one count of the mouse moves the pen. It follows the sensitivity the player has set,
     * but only by the root of what the view does: hardly anyone could trace with the pen as fast or
     * as slow as the view is at the ends of that setting.
     *
     * @param sensitivity as in the game's options, from 0 to 1
     * @param speed the player's own factor
     */
    public static double perCount(double sensitivity, double speed) {
        double part = sensitivity * 0.6 + 0.2;
        double view = part * part * part * 8;
        return Math.sqrt(view) * speed / COUNTS;
    }

    /**
     * Moves the pen.
     *
     * @param now in milliseconds, from any beginning
     * @return whether that set a new point
     */
    public boolean move(double right, double down, int now) {
        if (right == 0 && down == 0) {
            return false;
        }
        if (startedAt < 0) {
            startedAt = now;
        }
        time = Math.max(time, now - startedAt);
        x = Math.clamp(x + right, -EDGE, EDGE);
        y = Math.clamp(y + down, -EDGE, EDGE);
        TracePoint last = points.getLast();
        double moved = Math.hypot(x - last.x(), y - last.y());
        if (moved < spacing) {
            return false;
        }
        length += moved;
        points.add(new TracePoint((float) x, (float) y, time));
        // One place stays free for where the pen ends.
        if (points.size() >= Judge.MOST_POINTS - 1) {
            thin();
        }
        return true;
    }

    /** Too long for so many points: every second one goes, except at the ends. */
    private void thin() {
        List<TracePoint> kept = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (i % 2 == 0 || i == points.size() - 1) {
                kept.add(points.get(i));
            }
        }
        points.clear();
        points.addAll(kept);
        spacing *= 2;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double length() {
        return length;
    }

    /** What was drawn up to now, ending where the pen is. */
    public List<TracePoint> trace() {
        List<TracePoint> trace = new ArrayList<>(points);
        TracePoint now = new TracePoint((float) x, (float) y, time);
        if (now.x() != trace.getLast().x() || now.y() != trace.getLast().y()) {
            trace.add(now);
        }
        return trace;
    }
}
