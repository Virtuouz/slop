package io.github.virtuouz.slop.combat.impl.effect;

import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.world.phys.Vec3;

/**
 * The light that an edge leaves behind on an exact path. It is looked up at fixed moments, and more
 * often the faster the blade turns, so it is the same at any frame rate. What was left stays where
 * it is, also after the move is over.
 */
public final class Wake {
    /** So many places a full turn has at least. */
    public static final int PER_TURN = 32;

    // So many a tick at least: a whole turn in less than three ticks needs more.
    private static final int PER_TICK = 12;
    private static final int MOST = 16;

    /** After this part of a full turn the light is gone, so that it never closes to a disc. */
    static final double OPEN = 0.72;

    // Slower than this, in blocks a tick, leaves nothing, and about twice as much all. So a cut
    // has its light from its very start, but not the end of a wind-up or the way back to rest.
    private static final double SLOW = 0.3;
    private static final double RISES = 2.6;
    // Faster than this it was put somewhere else.
    private static final double JUMPS = 15;
    // Light comes up no faster than this a tick, so that it begins as thin as it ends.
    private static final double KINDLES = 1.6;
    // From where to where an edge goes along itself rather than across.
    private static final double SLANTS = 0.8;
    private static final double STABS = 0.96;
    // From where to where an edge is drawn back along itself, which leaves nothing: only the way in
    // is the blow.
    private static final double DRAWN = 0.3;
    private static final double BACK = 0.75;

    /**
     * A place on the path.
     *
     * @param joined whether the light reaches back to the one before
     * @param lit how bright it was made, from 0 to 1
     * @param stabs how much the edge went point first, along itself, from 0 to 1
     * @param turned how far the blade had turned in all, in full turns
     */
    public record Mark(Cut cut, boolean joined, double lit, double stabs, double turned) {}

    /** Hears of all pieces that can be seen, oldest first. The ages go from 0 to 1. */
    @FunctionalInterface
    public interface Strip {
        void draw(Mark from, double fromAge, Mark to, double toAge);
    }

    private final ArrayList<Mark> marks = new ArrayList<>();
    // From the last fixed moment up to now. Made anew for each picture.
    private final ArrayList<Mark> tail = new ArrayList<>();
    private double reached = Double.NaN;
    private double shown = Double.NEGATIVE_INFINITY;

    public void clear() {
        marks.clear();
        tail.clear();
        reached = Double.NaN;
        shown = Double.NEGATIVE_INFINITY;
    }

    /** Whether nothing is left to be seen. */
    public boolean isEmpty() {
        return marks.isEmpty() && tail.isEmpty();
    }

    /**
     * Follows the edge up to a moment.
     *
     * @param from nothing before this moment is asked for
     * @param life how many ticks the light lasts
     * @param path where the edge is at a moment, or null if nobody knows
     * @param glow how bright a moment is to be, from 0 to 1. Where it is 0, the path isn't asked
     */
    public void follow(
            double now,
            double from,
            double life,
            DoubleFunction<Cut> path,
            DoubleUnaryOperator glow) {
        if (now < shown - 1) {
            clear();
        }
        shown = now;
        tail.clear();
        forget(now, life);
        if (Double.isNaN(reached) || reached < now - life || reached < from) {
            reached = Math.max(from, now - life);
        }
        while (true) {
            double next = (Math.floor(reached * PER_TICK + 1e-6) + 1) / PER_TICK;
            if (next > now) {
                break;
            }
            span(marks, reached, next, path, glow);
            reached = next;
        }
        if (now > reached + 1e-6) {
            span(tail, reached, now, path, glow);
        }
    }

    /** Nothing moves the edge any more, and what it left fades. */
    public void rest(double now, double life) {
        shown = Math.max(shown, now);
        // The end of a move is one more place, where the blade was last seen.
        if (!tail.isEmpty()) {
            reached = tail.getLast().cut.time();
            marks.addAll(tail);
            tail.clear();
        }
        forget(now, life);
    }

    private void forget(double now, double life) {
        int old = 0;
        while (old < marks.size() && age(marks.get(old), now, life) >= 1) {
            old++;
        }
        marks.subList(0, old).clear();
    }

    private void span(
            List<Mark> out,
            double from,
            double to,
            DoubleFunction<Cut> path,
            DoubleUnaryOperator glow) {
        if (glow.applyAsDouble(from) <= 0 && glow.applyAsDouble(to) <= 0) {
            return;
        }
        Cut end = path.apply(to);
        if (end == null) {
            return;
        }
        Mark before = marks.isEmpty() ? null : marks.getLast();
        if (before == null || Math.abs(before.cut.time() - from) > 1e-6) {
            Cut begin = path.apply(from);
            if (begin == null) {
                return;
            }
            before = new Mark(begin, false, 0, 0, before == null ? 0 : before.turned);
            out.add(before);
        }
        double turns = angle(before.cut, end) / (2 * Math.PI);
        int parts = Math.clamp((int) Math.ceil(turns * PER_TURN), 1, MOST);
        double start = before.cut.time();
        for (int i = 1; i <= parts; i++) {
            Cut cut = i == parts ? end : path.apply(start + (to - start) * i / parts);
            if (cut != null) {
                before = mark(before, cut, glow.applyAsDouble(cut.time()));
                out.add(before);
            }
        }
    }

    private static Mark mark(Mark before, Cut cut, double glow) {
        Vec3 step = cut.tip().subtract(before.cut.tip());
        double ticks = cut.time() - before.cut.time();
        double way = step.length();
        double turned = before.turned + angle(before.cut, cut) / (2 * Math.PI);
        if (way > JUMPS * ticks) {
            return new Mark(cut, false, 0, 0, turned);
        }
        double along = way < 1e-9 ? 0 : step.dot(blade(cut)) / way;
        double forth = 1 - Math.clamp((-along - DRAWN) / (BACK - DRAWN), 0, 1);
        double bright = Math.clamp((way / ticks - SLOW) * RISES, 0, 1) * glow * forth;
        double lit = Math.min(bright, before.lit + KINDLES * ticks);
        double part = Math.clamp((along - SLANTS) / (STABS - SLANTS), 0, 1);
        return new Mark(cut, true, lit, part * part * (3 - 2 * part), turned);
    }

    private static Vec3 blade(Cut cut) {
        return cut.tip().subtract(cut.inside()).normalize();
    }

    private static double angle(Cut a, Cut b) {
        Vec3 from = blade(a);
        Vec3 to = blade(b);
        // Exact for small angles too, unlike the arc cosine.
        return 2 * Math.atan2(from.subtract(to).length(), from.add(to).length());
    }

    private double age(Mark mark, double now, double life) {
        double turned = (tail.isEmpty() ? marks.getLast() : tail.getLast()).turned;
        return Math.max((now - mark.cut.time()) / life, (turned - mark.turned) / OPEN);
    }

    public void draw(double now, double life, Strip out) {
        Mark before = null;
        double beforeAge = 1;
        for (int i = 0; i < marks.size() + tail.size(); i++) {
            Mark mark = i < marks.size() ? marks.get(i) : tail.get(i - marks.size());
            double age = Math.clamp(age(mark, now, life), 0, 1);
            if (before != null && mark.joined && beforeAge < 1 && before.lit + mark.lit > 0.01) {
                out.draw(before, beforeAge, mark, age);
            }
            before = mark;
            beforeAge = age;
        }
    }
}
