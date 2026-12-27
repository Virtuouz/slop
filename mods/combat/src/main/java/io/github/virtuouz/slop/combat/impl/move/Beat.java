package io.github.virtuouz.slop.combat.impl.move;

/** What happens in a running move by the clock alone, whether or not it meets anybody. */
public enum Beat {
    /** A node begins, also the first one. */
    NODE,
    /** From now on the blade of a blow can hurt. */
    STRIKE,
    /** A weapon leaves the hand. */
    LEAVE,
    /** It is in the hand again. A move that breaks off before that has no such beat. */
    BACK
}
