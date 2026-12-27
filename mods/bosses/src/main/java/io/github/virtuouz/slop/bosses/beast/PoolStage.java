package io.github.virtuouz.slop.bosses.beast;

/** What a pool shows. The attack and its painter agree on it by the number. */
public final class PoolStage {
    /** It hunts whoever is marked, or she sinks into it. */
    public static final int HUNTS = 0;

    /** It lies still: she comes straight up, and hits all of the ring around it. */
    public static final int UPPERCUT = 1;

    /** It lies still: she comes up to her waist, and swipes over the marked side. */
    public static final int SWIPE = 2;

    /** She rises from it and does nothing. */
    public static final int RISE = 3;

    /** She is out, or has left it for a portal. */
    public static final int CLOSES = 4;

    /** Ticks until a pool is there, and until it is gone. */
    public static final int OPENS = 10;

    public static final int CLOSE_TICKS = 12;

    private PoolStage() {}
}
