package io.github.virtuouz.slop.bosses.attack;

/** How an attack came to its end. */
public enum Ending {
    /** By itself. */
    WHOLE,
    /** The boss fell into its weak state. */
    WEAK,
    /** A new phase began. */
    PHASE,
    /** The boss left the world for a moment. */
    VANISHED,
    /** An operator or the attack itself stopped it, or it went on for longer than its kind may. */
    STOPPED,
    /** The boss changed into another form. */
    CHANGED,
    DIED,
    /** Nobody was left, and the boss gave up. */
    GAVE_UP,
    /** Its chunk was unloaded, or the server stops. */
    UNLOADED;

    /** Whether a kind of attack may go on through it. */
    boolean canBeSurvived() {
        return this == WEAK || this == PHASE || this == VANISHED;
    }
}
