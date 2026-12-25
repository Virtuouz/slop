package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Hands and weapons in one's own view, in blocks from the eyes: x to the right, y up and z back.
 *
 * @param other the other hand, or null while it is out of sight
 */
public record OwnView(Held main, @Nullable Held other) {
    private static final float PIXEL = 1 / 16F;
    // Where the shoulder of the main hand's arm is, beside, above and behind the eyes.
    private static final Vector3f SHOULDER = new Vector3f(0.5F, -0.75F, -0.04F);

    /**
     * One hand.
     *
     * @param grip where the grip of its weapon is, which is not always where the hand is
     * @param blade where the weapon points
     * @param flat where its flat side faces
     */
    public record Held(OwnArm arm, Vector3f grip, Vector3f blade, Vector3f flat) {}

    /**
     * @param p a pose's numbers, see {@link Channel}
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param length how long the weapon is from its grip to its tip
     * @param slim whether the arms are the narrow ones
     */
    public static OwnView of(double[] p, int side, float length, Holding holding, boolean slim) {
        Vector3f hand = numbers(p, Channel.VIEW_HAND, side);
        Vector3f blade = pointing(p, Channel.VIEW_BLADE, side);
        Vector3f flat = numbers(p, Channel.VIEW_FLAT, side);
        if (holding != Holding.BOTH) {
            Held main = one(hand, blade, flat, side, slim);
            Held other =
                    holding == Holding.PAIR
                            ? one(
                                    numbers(p, Channel.VIEW_OTHER, side),
                                    pointing(p, Channel.VIEW_OTHER_BLADE, side),
                                    numbers(p, Channel.VIEW_OTHER_FLAT, side),
                                    -side,
                                    slim)
                            : null;
            return new OwnView(main, other);
        }
        Shaft shaft = Shaft.of(p, length, PIXEL);
        OwnArm arm = arm(hand, blade, flat, side, slim);
        Vector3f there = new Vector3f(hand).fma(shaft.other(), blade);
        Vector3f free = numbers(p, Channel.VIEW_OTHER, side);
        float how = (float) Math.clamp(p[Channel.HOLD.at() + 2], 0.0, 1.0);
        OwnArm second = arm(free.lerp(there, how), blade, flat, -side, slim);
        Vector3f grip = new Vector3f(hand).fma(-shaft.main(), blade);
        return new OwnView(new Held(arm, grip, blade, flat), new Held(second, grip, blade, flat));
    }

    /**
     * An empty hand that reaches for the ground in a roll.
     *
     * @param how how far it has come up into sight, 0 to 1
     * @param side 1 for a right hand, -1 for a left one
     */
    public static OwnArm reaching(float how, int side, boolean slim) {
        Vector3f hand = new Vector3f(side * 0.3F, -1.0F + 0.56F * how, -0.72F);
        // The thumb points away, or one would look into the empty fist.
        Vector3f across = new Vector3f(-side * 0.6F, -0.25F, -0.75F).normalize();
        return arm(hand, across, new Vector3f(0, 1, 0), side, slim);
    }

    private static Held one(Vector3f hand, Vector3f blade, Vector3f flat, int side, boolean slim) {
        OwnArm arm = arm(hand, blade, flat, side, slim);
        Vector3f grip = new Vector3f(hand).fma(Skeleton.slide(blade.dot(arm.forearm())), blade);
        return new Held(arm, grip, blade, flat);
    }

    private static OwnArm arm(
            Vector3f hand, Vector3f blade, Vector3f flat, int side, boolean slim) {
        Vector3f shoulder = new Vector3f(SHOULDER).mul(side, 1, 1);
        Vector3f elbow = new Vector3f(side * 0.8F, -0.7F, 0.3F);
        return OwnArm.of(shoulder, hand, blade, flat, elbow, side, slim);
    }

    private static Vector3f numbers(double[] p, Channel channel, int side) {
        int at = channel.at();
        return new Vector3f((float) p[at] * side, (float) p[at + 1], (float) -p[at + 2]);
    }

    private static Vector3f pointing(double[] p, Channel channel, int side) {
        double aside = Math.toRadians(p[channel.at()]);
        double up = Math.toRadians(p[channel.at() + 1]);
        return new Vector3f(
                (float) (side * Math.sin(aside) * Math.cos(up)),
                (float) Math.sin(up),
                (float) (-Math.cos(aside) * Math.cos(up)));
    }
}
