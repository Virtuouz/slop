package io.github.virtuouz.slop.bosses.field;

/**
 * What one field has of one player. Being taken by a holding zone lasts: leaving the zone some
 * other way doesn't end it, only a way to get free, the field's end or getting out of its whole
 * reach. The server and the player's own game each keep one.
 */
public final class Grip {
    private boolean held;
    private int freeTicks;

    public boolean held() {
        return held;
    }

    /** Ticks for which no holding zone takes the player. */
    public int freeTicks() {
        return freeTicks;
    }

    public void take() {
        held = true;
    }

    public void drop() {
        held = false;
    }

    public void free(int ticks) {
        held = false;
        freeTicks = Math.max(freeTicks, ticks);
    }

    /** Once a tick. */
    public void tick() {
        if (freeTicks > 0) {
            freeTicks--;
        }
    }

    /** What the server says. */
    public void set(boolean held, int freeTicks) {
        this.held = held;
        this.freeTicks = freeTicks;
    }
}
