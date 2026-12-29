package io.github.virtuouz.slop.core.impl.fx;

import java.util.function.BiPredicate;

/**
 * Where something was in its last ticks, for what hangs on it and follows late: a flame, a cloak, a
 * trail. The part at the root asks for now, parts further out for longer ago; with sway they swing
 * past where the holder stopped and settle back. It is asked with the share of the tick that has
 * passed, so it is the same at every frame rate.
 *
 * @param <T> a place, or a place and a turning
 */
public final class Trail<T> {
    /** Between two of them; a share below 0 goes on past the first, away from the second. */
    @FunctionalInterface
    public interface Blend<T> {
        T between(T one, T other, float share);
    }

    private final Object[] past;
    private final Blend<T> blend;
    private final BiPredicate<T, T> jumped;
    private int remembered;
    private long last = Long.MIN_VALUE;

    /**
     * @param ticks how long ago it can be asked for
     * @param jumped whether from one tick to the next it went so far that it wasn't a movement:
     *     nothing trails after a teleport
     */
    public Trail(int ticks, Blend<T> blend, BiPredicate<T, T> jumped) {
        past = new Object[Math.max(2, ticks + 2)];
        this.blend = blend;
        this.jumped = jumped;
    }

    /**
     * Once a tick, with where it is at the end of that tick. After a tick that was left out, as
     * when it was out of view, it begins anew.
     */
    public void tick(T now, long tick) {
        if (tick != last + 1 || remembered > 0 && jumped.test(at(0), now)) {
            remembered = 0;
        }
        last = tick;
        System.arraycopy(past, 0, past, 1, past.length - 1);
        past[0] = now;
        remembered = Math.min(past.length, remembered + 1);
    }

    /** Forgets where it was. */
    public void reset() {
        remembered = 0;
    }

    @SuppressWarnings("unchecked")
    private T at(int n) {
        return (T) past[Math.min(n, remembered - 1)];
    }

    /**
     * Where it was so many ticks ago.
     *
     * @param now where it is in this picture
     * @param partial the share of the tick that has passed
     */
    public T ago(T now, float partial, float ticks) {
        if (ticks <= 0 || remembered == 0) {
            return now;
        }
        if (ticks <= partial) {
            return blend.between(now, at(0), ticks / Math.max(partial, 1e-3F));
        }
        float x = ticks - partial;
        int n = (int) x;
        if (n >= remembered - 1) {
            return at(remembered - 1);
        }
        return blend.between(at(n), at(n + 1), x - n);
    }

    /**
     * Where a part hangs that follows so many ticks late.
     *
     * @param sway how far it swings on past where the holder is going, as a share of the way it
     *     came in the ticks before; 0 follows without swinging
     */
    public T late(T now, float partial, float ticks, float sway) {
        if (ticks <= 0 || remembered == 0) {
            return now;
        }
        T base = smooth(now, partial, ticks);
        // The root never swings: it is held.
        float swing = sway * Math.min(1, ticks);
        if (swing <= 0) {
            return base;
        }
        T before = smooth(now, partial, ticks + 1.5F + 0.5F * ticks);
        return blend.between(base, before, -swing);
    }

    /** Ticks are corners in a path; over the width of a tick they are rounded off. */
    private T smooth(T now, float partial, float ticks) {
        float half = Math.min(0.5F, ticks);
        return blend.between(
                ago(now, partial, ticks - half), ago(now, partial, ticks + half), 0.5F);
    }
}
