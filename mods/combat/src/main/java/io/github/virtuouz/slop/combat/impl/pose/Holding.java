package io.github.virtuouz.slop.combat.impl.pose;

/** What a player's hands do with their weapons, as it really is and not as a weapon is made. */
public enum Holding {
    /** The main hand has a weapon. The other hand is free, or has something that is no weapon. */
    ONE,
    /** Both hands are on one weapon. */
    BOTH,
    /** Each hand has its own weapon. */
    PAIR
}
