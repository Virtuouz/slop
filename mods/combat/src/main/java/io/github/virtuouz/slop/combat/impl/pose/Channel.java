package io.github.virtuouz.slop.combat.impl.pose;

import java.util.Locale;

/**
 * What a drawn pose says about a body, each a few numbers. Everything is seen from the player: to
 * the main hand's side, up, and forward, so that a left-handed player is the mirror image. Places
 * are in the model's pixels, up from the ground.
 *
 * <p>Files say where a blade points by two angles. A pose holds it as a direction of three parts
 * instead: near straight up, angles jump where the blade hardly moves.
 */
public enum Channel {
    /** Where the hips are, away from where they are when standing straight. */
    HIPS(6, 12, 12),
    /** How far the hips and the chest are turned to the main hand's side. */
    TURN(90, 120),
    /** How far the chest leans forward and to the main hand's side. */
    LEAN(90, 60),
    /**
     * How far the whole body has turned about itself with everything it holds, to the main hand's
     * side. A whole turn is where it began, so the next attack goes on from 0. The view and where
     * the player looks don't turn.
     */
    SPIN(720),
    /** Where the hand with the weapon is. */
    HAND(32, 48, 32),
    /** Where the blade points: to the main hand's side, and up. Past 90 it points back over. */
    BLADE(360, 180),
    /** Where the blade's flat side faces, as a direction of three parts. */
    FLAT(1, 1, 1),
    /** Where the other hand is. */
    OTHER_HAND(32, 48, 32),
    /** Where the blade in the other hand points, of a pair. */
    OTHER_BLADE(360, 180),
    /** Where the flat side of the blade in the other hand faces. */
    OTHER_FLAT(1, 1, 1),
    /**
     * Where on a weapon the main hand holds it and where the other one does, in parts of the way
     * from its grip to its tip, below 0 toward its other end. The third number is how much the
     * other hand is on it at all, 0 to 1. Only counts while both hands are on the weapon.
     */
    HOLD(1, 1, 1),
    /** Where the foot across from the weapon is. */
    FRONT_FOOT(24, 24, 24),
    /** Where the foot on the weapon's side is. */
    REAR_FOOT(24, 24, 24),
    /** In one's own view, where the hand is, in blocks from the eyes. */
    VIEW_HAND(2, 2, 2),
    /** In one's own view, where the blade points. */
    VIEW_BLADE(360, 180),
    /** In one's own view, where the blade's flat side faces. */
    VIEW_FLAT(1, 1, 1),
    /** In one's own view, where the other hand is. */
    VIEW_OTHER(2, 2, 2),
    /** In one's own view, where the blade in the other hand points. */
    VIEW_OTHER_BLADE(360, 180),
    /** In one's own view, where the flat side of the blade in the other hand faces. */
    VIEW_OTHER_FLAT(1, 1, 1),
    /**
     * In one's own view, where the forearm points, as a direction of three parts. Works itself out,
     * see {@link Forearm}.
     */
    VIEW_ARM(1, 1, 1),
    /** The same for the other hand's. */
    VIEW_OTHER_ARM(1, 1, 1),
    /** Display length, grip slide and distance from fist to striking centre, in blocks. */
    VIEW_FIT(2, 2, 2),
    /** How far the upper body follows the look, 0 to 1. */
    AIM(1),
    /**
     * How much walking shows in the legs and hips while the body moves, 0 to 1. At 0 they stay as
     * drawn, however it moves.
     */
    WALK(1),
    /** How far the back of the free blade settles onto the ground. */
    DRAG(1),
    /** Free arm heading, dip, elbow plane and fold in degrees. Zero fold uses the hand target. */
    EMPTY_ARM(180, 90, 180, 150),
    /** Empty sleeve swing in degrees at rest, walking and sprinting. */
    EMPTY_SWING(10, 45, 60);

    /** All numbers of a pose. */
    public static final int SIZE;

    static {
        int count = 0;
        for (Channel channel : values()) {
            channel.at = count;
            count += channel.size();
        }
        SIZE = count;
    }

    // What a file may say.
    private final double[] most;
    private int at;

    /**
     * @param most the largest number that makes sense, either way, for each of its numbers
     */
    Channel(double... most) {
        this.most = most;
    }

    /** Where its numbers begin among a pose's. */
    public int at() {
        return at;
    }

    /** How many numbers it has in a pose. */
    public int size() {
        return points() ? 3 : most.length;
    }

    /** How many numbers a file gives. */
    int given() {
        return most.length;
    }

    /** Whether it is only seen in one's own view. */
    boolean own() {
        return ordinal() >= VIEW_HAND.ordinal() && ordinal() <= VIEW_FIT.ordinal();
    }

    /** Whether it is where a blade points. */
    private boolean points() {
        return this == BLADE
                || this == OTHER_BLADE
                || this == VIEW_BLADE
                || this == VIEW_OTHER_BLADE;
    }

    /** A pose's numbers from a file's. */
    double[] numbers(double... given) {
        return points() ? Weapon.pointing(given[0], given[1]) : given;
    }

    double most(int number) {
        return most[number];
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
