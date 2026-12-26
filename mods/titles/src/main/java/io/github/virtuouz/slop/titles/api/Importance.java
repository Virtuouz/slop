package io.github.virtuouz.slop.titles.api;

/**
 * How important a card is, from 0 to 100. Of two at once the more important one shows. These are
 * the steps the mod's own cards use.
 */
public final class Importance {
    /** What is passed every day, such as a biome that is known already. */
    public static final int EVERYDAY = 20;

    /** Something new, such as a biome entered for the first time. */
    public static final int NOTABLE = 40;

    /** From here on a card also shows during a fight. */
    public static final int IN_FIGHTS = 60;

    /** The arrival of a boss. */
    public static final int GRAND = 90;

    private Importance() {}
}
