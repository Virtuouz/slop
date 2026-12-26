package io.github.virtuouz.slop.downed.impl;

/**
 * A key that has to be held for a while, so that nobody does by accident what it does. One that was
 * already down before it meant anything has to be let go first.
 */
public final class Holding {
    private boolean pressed;
    private boolean counts;
    private int ticks;

    /**
     * Once a tick.
     *
     * @param means whether the key does anything now
     * @param needed ticks, 0 for at once
     * @return true in the one tick in which it was held long enough
     */
    public boolean tick(boolean means, boolean down, int needed) {
        boolean fresh = down && !pressed;
        pressed = down;
        if (!means || !down) {
            counts = false;
            ticks = 0;
            return false;
        }
        if (fresh) {
            counts = true;
        } else if (counts) {
            ticks++;
        }
        if (!counts || ticks < needed) {
            return false;
        }
        counts = false;
        ticks = 0;
        return true;
    }

    /** Ticks it has been held. */
    public int ticks() {
        return ticks;
    }

    public boolean counts() {
        return counts;
    }
}
