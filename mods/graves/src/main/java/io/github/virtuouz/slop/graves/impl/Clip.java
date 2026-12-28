package io.github.virtuouz.slop.graves.impl;

import java.util.Locale;

/** What Sorrow can be seen doing. Each is a clip of the same name in its art. */
public enum Clip {
    IDLE(0),
    ARRIVE(11.3),
    KNEEL(2.8),
    KNEEL_IDLE(0),
    TRADE(2.4),
    RISE(2.6),
    SMELL(7),
    HURT(4.4),
    LEAVE(11.8);

    /** Over how many ticks a clip begins out of the one before it. */
    public static final int BLEND = 5;

    private final double seconds;

    Clip(double seconds) {
        this.seconds = seconds;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether it goes on until something else happens. */
    public boolean loops() {
        return seconds == 0;
    }

    double seconds() {
        return seconds;
    }

    /** It steps out of a slit in the air: blended, the whole horse would show for a moment. */
    public int blend() {
        return this == ARRIVE ? 0 : BLEND;
    }

    /** Until the next one begins. */
    int ticks() {
        return (int) Math.ceil(seconds * 20) + blend();
    }

    /** What follows by itself. Nothing does after it has left. */
    Clip next() {
        return switch (this) {
            case KNEEL, KNEEL_IDLE, TRADE -> KNEEL_IDLE;
            default -> IDLE;
        };
    }

    /** Whether it is on the ground before its customers. */
    public boolean kneels() {
        return next() == KNEEL_IDLE;
    }
}
