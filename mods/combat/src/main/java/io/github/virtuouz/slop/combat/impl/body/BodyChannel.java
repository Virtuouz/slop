package io.github.virtuouz.slop.combat.impl.body;

import java.util.Locale;

/**
 * What a key of a body movement says, each a few numbers. As in the files of the weapons,
 * everything is seen from the player: to the main hand's side, up, and forward, so that a
 * left-handed player is the mirror image. Places are in the model's pixels, up from the ground.
 */
public enum BodyChannel {
    /** Where the hips are, away from where they are when standing straight. */
    HIPS(30, 0, 0, 0),
    /** How the chest is turned: forward, to the main hand's side, and leaning to that side. */
    CHEST(360, 0, 0, 0),
    /** How far the waist bends the chest forward from the hips, and turns it to the side. */
    WAIST(120, 0, 0),
    /** How the head is turned: down, to the main hand's side, and leaning to that side. */
    HEAD(180, 0, 0, 0),
    /** How far the head follows the player's look instead, 0 to 1. */
    LOOK(1, 1),
    /** How far the head turns to the other one instead, 0 to 1. */
    LOOK_AT_OTHER(1, 0),
    HAND(48, 6.3, 12.8, 0.8),
    /** Where the elbow points, as a direction. */
    ELBOW(1, 0.3, 0, -1),
    OTHER_HAND(48, -6.3, 12.8, 0.8),
    OTHER_ELBOW(1, -0.3, 0, -1),
    /** The foot on the main hand's side. */
    FOOT(48, 2, 0, 0),
    /** How far that knee points outward from where the hips face. */
    KNEE(4, 0.1),
    OTHER_FOOT(48, -2, 0, 0),
    OTHER_KNEE(4, 0.1),
    /** Where the main hand's weapon points: degrees to the main hand's side, and up. */
    BLADE(360, 0, 40),
    /** Where its flat side faces, as a direction. */
    FLAT(1, 1, 0, 0),
    /** How far the main hand's item lies on the ground instead of being held, 0 to 1. */
    LAID(1, 0),
    /** Where it lies then. */
    LAID_AT(48, 10, 0.6, 4),
    /** How much there is to be seen of what the other hand holds, 0 to 1. */
    OTHER_ITEM(1, 1),
    /**
     * How far the main hand and the other one go to the other one's body, 0 to 1. The hands are
     * drawn as if that were {@link Meeting#AHEAD} in front.
     */
    TOUCH(1, 0, 0),
    /** The same for the place in the middle between the two. */
    CLASP(1, 0, 0),
    /** How far the body turns to the other one, and is drawn at a good distance, 0 to 1. */
    FACE(1, 0),
    /** How far the body lies along the slope of the ground, 0 to 1. */
    GROUND(1, 0),
    /** In one's own view, where the main hand is, in blocks from the eyes. */
    VIEW_HAND(3, 0.45, -1.5, 0.6),
    /** In one's own view, where that forearm points. */
    VIEW_ARM(1, -0.2, 0.3, 1),
    /** In one's own view, where that thumb points. */
    VIEW_THUMB(1, 0, 1, 0),
    VIEW_OTHER_HAND(3, -0.45, -1.5, 0.6),
    VIEW_OTHER_ARM(1, 0.2, 0.3, 1),
    VIEW_OTHER_THUMB(1, 0, 1, 0),
    /** In one's own view, where the main hand's weapon points. */
    VIEW_BLADE(360, 0, 60),
    VIEW_FLAT(1, 1, 0, 0),
    /** In one's own view, how much there is to be seen of what the main hand holds, 0 to 1. */
    VIEW_ITEM(1, 0);

    /** All numbers of a pose. */
    public static final int SIZE;

    private static final double[] STANDING;

    static {
        int count = 0;
        for (BodyChannel channel : values()) {
            channel.at = count;
            count += channel.usual.length;
        }
        SIZE = count;
        STANDING = new double[SIZE];
        for (BodyChannel channel : values()) {
            System.arraycopy(channel.usual, 0, STANDING, channel.at, channel.usual.length);
        }
    }

    private final double most;
    private final double[] usual;
    private int at;

    /**
     * @param most the largest number that makes sense, either way
     * @param usual its numbers for somebody who just stands
     */
    BodyChannel(double most, double... usual) {
        this.most = most;
        this.usual = usual;
    }

    /** Somebody who just stands. */
    public static double[] standing() {
        return STANDING.clone();
    }

    /** Where its numbers begin among a pose's. */
    public int at() {
        return at;
    }

    public int size() {
        return usual.length;
    }

    double most() {
        return most;
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
