package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Steering;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * What the presses of the attack key come to: a tap is a light attack, holding it a heavy one. A
 * swing may buffer a press before its ordinary opening.
 */
public final class AttackKey {
    /**
     * The last ticks of a swing already count as after it. A combo's swings aren't equally long and
     * nobody clicks to the tick, so clicking steadily would otherwise lose every click that comes a
     * moment early. By then the weapon has stopped or is on its way back.
     */
    public static final double GRACE = 4;

    public enum Kind {
        LIGHT,
        HEAVY
    }

    private enum Press {
        NONE,
        SWING,
        MINE,
        /** It came during a swing. It stays without effect until the key is let go. */
        NOTHING
    }

    // In a profile window only the first down can become a hold.
    private boolean firstOnly;
    private double replaceUntil = Double.NEGATIVE_INFINITY;
    private boolean replaced;

    public void buffer(double first, double open) {
        openAt = first;
        replaceUntil = open;
    }

    public boolean replaced() {
        boolean result = replaced;
        replaced = false;
        return result;
    }

    private boolean discarded;

    public boolean discarded() {
        return discarded;
    }

    private boolean suppressed;

    public void guard(boolean down) {
        forget();
        open();
        suppressed = down;
        unread = false;
    }

    public boolean suppressed() {
        return suppressed;
    }

    public void firstOnly(boolean value) {
        firstOnly = value;
    }

    // What the current press does: it keeps doing it until released.
    private Press press = Press.NONE;
    // The attack to swing as soon as the last one's time is over, or null.
    @Nullable private Kind wanted;
    // When the press that may still become a heavy attack began, or -1.
    private long heldSince = -1;
    // The movement keys held at the last click that became an attack, and whether they are still to
    // be read.
    private Steering clicked = Steering.NONE;
    private boolean unread;
    // From when on a press counts again.
    private double openAt = -1.0E9;

    /**
     * The key is down or was clicked.
     *
     * @param now the tick that is just beginning
     * @param clicks how often it was pressed since the last tick
     * @param mines whether a press now would mine a block
     * @param heavy whether the weapon has a heavy attack
     * @return whether the press is the engine's, and the game's own attacking and mining stay out
     */
    public boolean press(long now, int clicks, BooleanSupplier mines, boolean heavy) {
        discarded = false;
        if (suppressed) return true;
        if (clicks > 0 || press == Press.NONE) {
            if (clicks > 0 && now >= openAt && now < replaceUntil && coming()) {
                forget();
                replaced = true;
            }
            if (heldSince >= 0) {
                // Clicked again before the last press was settled: that one was a tap, and this
                // one already comes during its swing.
                wanted = Kind.LIGHT;
                heldSince = -1;
                discarded = clicks > 0;
                press = Press.NOTHING;
            } else if (wanted != null || now < openAt) {
                discarded = clicks > 0;
                press = Press.NOTHING;
            } else {
                press = mines.getAsBoolean() ? Press.MINE : Press.SWING;
                if (clicks > 0 && press == Press.SWING) {
                    unread = true;
                    if (heavy && !(firstOnly && clicks > 1 && now >= replaceUntil)) {
                        heldSince = now - 1;
                    } else {
                        wanted = Kind.LIGHT;
                    }
                }
            }
        } else if (heldSince >= 0 && mines.getAsBoolean()) {
            // The crosshair moved on to a block while holding: they want to mine it.
            press = Press.MINE;
            heldSince = -1;
        }
        return press != Press.MINE;
    }

    /** The key is the game's own again, such as with another item in the hand. */
    public void leave() {
        press = Press.NONE;
        heldSince = -1;
    }

    /**
     * Once a tick, after the key was read.
     *
     * @param down whether the key is down
     * @param screen whether a screen is open: opening one lets go of every key, which is no tap
     * @param holdTicks how long a heavy attack is held
     */
    public void tick(long now, boolean down, boolean screen, int holdTicks) {
        if (!down) {
            suppressed = false;
            press = Press.NONE;
        }
        if (heldSince < 0) {
            return;
        }
        if (screen) {
            heldSince = -1;
        } else if (!down) {
            wanted = Kind.LIGHT;
            heldSince = -1;
        } else if (now - heldSince >= holdTicks) {
            wanted = Kind.HEAVY;
            heldSince = -1;
        }
    }

    /**
     * Where an attack goes that would begin now: where the player steers now, or did at the click
     * if they have let go since. A click may come a moment before the attack can begin.
     *
     * @param held the movement keys held now. Asked for once a tick, after the keys were read
     */
    public Steering steering(Steering held) {
        if (unread) {
            unread = false;
            clicked = held;
        }
        return held.equals(Steering.NONE) ? clicked : held;
    }

    /**
     * The player moves until {@code end}, and presses before that do nothing.
     *
     * @param after how long before that end the hit is, which the grace never reaches
     */
    public void busy(double end, double after) {
        busyUntil(end - Math.min(GRACE, after / 2));
    }

    /** Remember one early press. The swing timer still decides when it starts. */
    public void swing(double end, double after, double buffer) {
        double open = end - Math.min(GRACE, after / 2);
        buffer(open - buffer, open);
    }

    /** The same for a move, which says itself from when on a press counts. */
    public void busyUntil(double open) {
        buffer(open, Double.NEGATIVE_INFINITY);
    }

    /** The movement was cut short, so that a press counts again. */
    public void open() {
        busyUntil(-1.0E9);
    }

    /** What was pressed and hasn't started yet is off. */
    public void forget() {
        wanted = null;
        heldSince = -1;
    }

    /** The attack that waits to start, or null. */
    @Nullable
    public Kind wanted() {
        return wanted;
    }

    /** Whether an attack is coming, though perhaps not yet which one. */
    public boolean coming() {
        return wanted != null || heldSince >= 0;
    }
}
