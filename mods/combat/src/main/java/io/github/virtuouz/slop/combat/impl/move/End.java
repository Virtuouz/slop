package io.github.virtuouz.slop.combat.impl.move;

/** Why a move is over. */
public enum End {
    /** It ran to its end. */
    DONE,
    /** A leap didn't come down in time. */
    FELL,
    ROLLED,
    /** Death, a swapped weapon, being held, or whoever asked for it stopped it. */
    STOPPED,
    /** It never began. */
    REFUSED
}
