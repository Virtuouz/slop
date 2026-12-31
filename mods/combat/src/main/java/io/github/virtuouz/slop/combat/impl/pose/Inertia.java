package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;

/** A rendered pose history for one body or one first-person hand. Times are game ticks. */
public final class Inertia<T> {
    @FunctionalInterface
    public interface Shift<T> {
        /** Apply a multiple of the motion from start to finish to the current drawing. */
        T apply(T drawing, T finish, T start, float scale);
    }

    private record Sample<T>(double time, T pose) {}

    private record Join<T>(
            Sample<T> previous, Sample<T> last, T origin, Sample<T> entry, double end) {}

    private final Shift<T> shift;
    private int change;
    @Nullable private Sample<T> previous;
    @Nullable private Sample<T> last;
    @Nullable private Join<T> join;
    private T incoming;
    private T filtered;
    private double remaining;

    public Inertia(Shift<T> shift) {
        this.shift = shift;
    }

    /** A repeated render must not replace a velocity sample. */
    public T at(int visit, double now, double end, T drawing, Shift<T> offset) {
        if (last != null && now <= last.time) return last.pose;
        if (visit != change) {
            change = visit;
            join = null;
            incoming = drawing;
            filtered = drawing;
            remaining = 1;
            if (visit == 0) last = null;
            if (last != null && now < end && now - last.time < end - now) {
                // Continue across the frame interval. A view hidden for the whole
                // transition has no usable velocity.
                Sample<T> before = previous == null ? last : previous;
                T origin = advance(last.pose, before, last, now - last.time);
                join = new Join<>(before, last, origin, new Sample<>(now, drawing), end);
            }
        }
        if (join != null && now >= join.end) join = null;
        T result = join == null ? drawing : blend(join, now, drawing, offset);
        previous = last;
        last = new Sample<>(now, result);
        return result;
    }

    /** Feed back the result after grip and contact constraints, before the next frame. */
    public void shown(double now, T pose) {
        if (last != null && last.time == now && last.pose != pose) last = new Sample<>(now, pose);
    }

    private T advance(T pose, Sample<T> a, Sample<T> b, double ticks) {
        if (a == b) return pose;
        return shift.apply(pose, b.pose, a.pose, (float) (ticks / (b.time - a.time)));
    }

    private T blend(Join<T> j, double now, T drawing, Shift<T> offset) {
        double elapsed = now - j.entry.time;
        if (elapsed == 0) return j.origin;
        // Cancel each incoming increment, not a projection of the first one.
        // The first two samples can straddle a change of plant or a fast turn.
        double u = elapsed / (j.end - j.entry.time);
        double decay = (1 - u) * (1 - u);
        T step = shift.apply(drawing, incoming, drawing, (float) decay);
        filtered = shift.apply(step, filtered, incoming, (float) (decay / remaining));
        incoming = drawing;
        remaining = decay;
        // Cubic Hermite residual. Apply the fixed offset before the old velocity.
        T pose = offset.apply(filtered, j.origin, j.entry.pose, (float) ((1 + 2 * u) * decay));
        return advance(pose, j.previous, j.last, elapsed * decay);
    }
}
