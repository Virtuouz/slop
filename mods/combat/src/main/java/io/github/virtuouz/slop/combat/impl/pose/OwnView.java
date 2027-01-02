package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Hands and weapons in one's own view, in blocks from the eyes: x to the right, y up and z back.
 *
 * @param other the other hand, or null while it is out of sight
 */
public record OwnView(Held main, @Nullable Held other) {
    public record Fit(float length, float slide, float reach) {
        public Vector3f grip(OwnHold hand) {
            return new Vector3f(hand.fist()).fma(-slide, hand.blade());
        }

        public static Fit of(double[] pose) {
            int at = Channel.VIEW_FIT.at();
            return new Fit((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
        }
    }

    private static final float PIXEL = 1 / 16F;
    // Where the shoulder of the main hand's arm is, beside, above and behind the eyes.
    private static final Vector3f SHOULDER = new Vector3f(0.5F, -0.75F, -0.04F);

    // From the hand to somewhere out of sight.
    static final float LONG = 0.9F;

    /**
     * One hand.
     *
     * @param grip where the grip of its weapon is, which is not always where the hand is
     * @param blade where the weapon points
     * @param flat where its picture's front faces, see {@link Edge}
     */
    public record Held(OwnArm arm, Vector3f grip, Vector3f blade, Vector3f flat) {
        /** Fade the shaft offset along the turning weapon as the drawing takes the grip. */
        public Vector3f gripDuring(OwnHold drawn, float weight) {
            float along = new Vector3f(grip).sub(arm.fist()).dot(blade);
            return new Vector3f(drawn.fist()).fma((1 - weight) * along, drawn.blade());
        }
    }

    /**
     * @param p a pose's numbers, see {@link Channel}
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param length how long the weapon is from its grip to its tip
     * @param slim whether the arms are the narrow ones
     */
    public static OwnView of(double[] p, int side, float length, Holding holding, boolean slim) {
        Vector3f hand = numbers(p, Channel.VIEW_HAND, side);
        Vector3f blade = numbers(p, Channel.VIEW_BLADE, side).normalize();
        Vector3f flat = Edge.inHand(numbers(p, Channel.VIEW_FLAT, side), side);
        Vector3f forearm = numbers(p, Channel.VIEW_ARM, side);
        if (holding != Holding.BOTH) {
            Held main = new Held(fist(hand, blade, forearm, side, slim), hand, blade, flat);
            Held other = holding == Holding.PAIR ? pairs(p, side, slim) : null;
            return new OwnView(main, other);
        }
        Shaft shaft = Shaft.of(p, length, PIXEL);
        OwnArm arm = fist(hand, blade, forearm, side, slim);
        Vector3f there = new Vector3f(hand).fma(shaft.other(), blade);
        Vector3f free = numbers(p, Channel.VIEW_OTHER, side);
        float how = (float) Math.clamp(p[Channel.HOLD.at() + 2], 0.0, 1.0);
        OwnArm second =
                fist(
                        free.lerp(there, how),
                        blade,
                        numbers(p, Channel.VIEW_OTHER_ARM, side),
                        -side,
                        slim);
        var fit = Fit.of(p);
        Vector3f grip =
                new Vector3f(hand).fma(fit.length() > 0 ? -fit.slide() : -shaft.main(), blade);
        return new OwnView(new Held(arm, grip, blade, flat), new Held(second, grip, blade, flat));
    }

    private static Held pairs(double[] p, int side, boolean slim) {
        Vector3f hand = numbers(p, Channel.VIEW_OTHER, side);
        Vector3f blade = numbers(p, Channel.VIEW_OTHER_BLADE, side).normalize();
        Vector3f flat = Edge.inHand(numbers(p, Channel.VIEW_OTHER_FLAT, side), -side);
        Vector3f forearm = numbers(p, Channel.VIEW_OTHER_ARM, side);
        return new Held(fist(hand, blade, forearm, -side, slim), hand, blade, flat);
    }

    /**
     * An empty hand that reaches for the ground in a roll.
     *
     * @param how how far it has come up into sight, 0 to 1
     * @param side 1 for a right hand, -1 for a left one
     */
    public static OwnArm reaching(float how, int side, boolean slim) {
        Vector3f hand = new Vector3f(side * 0.3F, -1.0F + 0.56F * how, -0.72F);
        Vector3f across = new Vector3f(-side * 0.6F, -0.25F, -0.75F).normalize();
        return arm(hand, across, side, slim);
    }

    private static OwnArm arm(Vector3f hand, Vector3f blade, int side, boolean slim) {
        Vector3f shoulder = new Vector3f(SHOULDER).mul(side, 1, 1);
        return OwnArm.of(shoulder, hand, new Vector3f(blade).mul(0.35F).add(0, 1, 0), side, slim);
    }

    /** An arm that points as the pose says, as far as its fist can hold the weapon so. */
    private static OwnArm fist(
            Vector3f hand, Vector3f blade, Vector3f forearm, int side, boolean slim) {
        Vector3f along = Forearm.held(forearm.normalize(), blade);
        Vector3f shoulder = new Vector3f(hand).fma(-LONG, along);
        // The thumb is on the weapon's side: the fist is closed around it.
        return OwnArm.of(shoulder, hand, blade, side, slim);
    }

    /** Where the arm with a pose's weapon is, which has no elbow and its thumb up. */
    static Weapon.Arm arm(double[] pose, int hand) {
        Vector3f fist = numbers(pose, hand > 0 ? Channel.VIEW_HAND : Channel.VIEW_OTHER, 1);
        Vector3f shoulder = new Vector3f(SHOULDER).mul(hand, 1, 1);
        Vector3f elbow = new Vector3f(shoulder).lerp(fist, 0.4F);
        return new Weapon.Arm(new Vector3f(elbow).add(0, 1, 0), elbow, fist, -hand, true);
    }

    private static Vector3f numbers(double[] p, Channel channel, int side) {
        int at = channel.at();
        return new Vector3f((float) p[at] * side, (float) p[at + 1], (float) -p[at + 2]);
    }
}
