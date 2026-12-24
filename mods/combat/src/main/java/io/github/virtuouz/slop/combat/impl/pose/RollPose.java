package io.github.virtuouz.slop.combat.impl.pose;

/** The shape of a roll over its time, from 0 to 1. */
public final class RollPose {
    private RollPose() {}

    /** How far the body has tumbled, in degrees. It ends upright again. */
    public static double turn(double part) {
        double p = Math.clamp(part, 0, 1);
        // Half even and half eased, so that it starts at once and lands softly.
        return 360 * (p + p * p * (3 - 2 * p)) / 2;
    }

    /** How far the limbs are drawn in, 0 to 1. */
    public static double tuck(double part) {
        return smooth(Math.clamp(Math.min(part / 0.2, (1 - part) / 0.25), 0, 1));
    }

    /** How far the hands and the weapon go down in first person, 0 to 1. */
    public static double duck(double part) {
        return Math.sin(Math.PI * Math.clamp(part, 0, 1));
    }

    private static double smooth(double p) {
        return p * p * (3 - 2 * p);
    }
}
