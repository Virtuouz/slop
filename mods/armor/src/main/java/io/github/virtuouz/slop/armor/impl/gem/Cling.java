package io.github.virtuouz.slop.armor.impl.gem;

/**
 * How long somebody clings to walls. The player's game and the server each keep their own, by the
 * same rules.
 */
public final class Cling {
    /** A hold costs at least this many ticks, or many short ones would climb any wall. */
    private static final int LEAST = 20;

    private int used;
    private int held;
    private boolean clinging;

    public boolean clinging() {
        return clinging;
    }

    /** Takes hold, if there is time left since they last stood. */
    public boolean start(int most) {
        if (clinging || used + LEAST > Math.max(most, LEAST)) {
            return false;
        }
        clinging = true;
        held = 0;
        return true;
    }

    /** One tick at the wall. Returns whether the time isn't up yet. */
    public boolean hold(int most) {
        held++;
        return used + held <= most;
    }

    public void end() {
        if (clinging) {
            clinging = false;
            used += Math.max(held, LEAST);
        }
    }

    /** They stand again, so all of the time is back. */
    public void land() {
        clinging = false;
        used = 0;
        held = 0;
    }
}
