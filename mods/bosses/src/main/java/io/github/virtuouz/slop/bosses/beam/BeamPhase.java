package io.github.virtuouz.slop.bosses.beam;

/** What a beam shows. The fire that follows has its own times, a spot at a time. */
public enum BeamPhase {
    CHARGE,
    SILENCE,
    LINE,
    COLUMN,
    FADE,
    /** Only fire is left, and then nothing. */
    FIRE;
}
