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

    // From this angle on, a shaft and the forearm are out of each other's way, in radians.
    private static final float CLEAR = (float) Math.toRadians(50);
    // How far the arm is then under the shaft's middle, in pixels.
    private static final float UNDER = 3;

    /**
     * One hand.
     *
     * @param grip where the grip of its weapon is, which is not always where the hand is
     * @param blade where the weapon points
     * @param flat where its picture's front faces, see {@link Edge}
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
        Vector3f blade = numbers(p, Channel.VIEW_BLADE, side).normalize();
        Vector3f flat = Edge.inHand(numbers(p, Channel.VIEW_FLAT, side), side);
        if (holding != Holding.BOTH) {
            Held main = one(hand, blade, flat, side, slim);
            Held other =
                    holding == Holding.PAIR
                            ? one(
                                    numbers(p, Channel.VIEW_OTHER, side),
                                    numbers(p, Channel.VIEW_OTHER_BLADE, side).normalize(),
                                    Edge.inHand(numbers(p, Channel.VIEW_OTHER_FLAT, side), -side),
                                    -side,
                                    slim)
                            : null;
            return new OwnView(main, other);
        }
        Shaft shaft = Shaft.of(p, length, PIXEL);
        OwnArm arm = beside(hand, blade, side, slim);
        Vector3f there = new Vector3f(hand).fma(shaft.other(), blade);
        Vector3f free = numbers(p, Channel.VIEW_OTHER, side);
        float how = (float) Math.clamp(p[Channel.HOLD.at() + 2], 0.0, 1.0);
        OwnArm second = beside(free.lerp(there, how), blade, -side, slim);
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
        Vector3f across = new Vector3f(-side * 0.6F, -0.25F, -0.75F).normalize();
        return arm(hand, across, side, slim);
    }

    private static Held one(Vector3f hand, Vector3f blade, Vector3f flat, int side, boolean slim) {
        OwnArm arm = arm(hand, blade, side, slim);
        Vector3f grip = new Vector3f(hand).fma(Skeleton.slide(blade.dot(arm.forearm())), blade);
        return new Held(arm, grip, blade, flat);
    }

    private static OwnArm arm(Vector3f hand, Vector3f blade, int side, boolean slim) {
        Vector3f shoulder = new Vector3f(SHOULDER).mul(side, 1, 1);
        return OwnArm.of(shoulder, hand, blade, side, slim);
    }

    /**
     * An arm whose hand is on a shaft that goes on behind it. Where the two would lie nearly in one
     * line, the shaft would come out of the arm here and there. The arm then leans further to the
     * side it is on already, and goes down until the shaft lies on it. The weapon stays where it
     * is.
     */
    private static OwnArm beside(Vector3f hand, Vector3f blade, int side, boolean slim) {
        Vector3f shoulder = new Vector3f(SHOULDER).mul(side, 1, 1);
        Vector3f forearm = new Vector3f(hand).sub(shoulder);
        float length = forearm.length();
        float angle = forearm.angle(blade);
        if (angle < CLEAR) {
            Vector3f aside = forearm.fma(-forearm.dot(blade), blade);
            if (aside.lengthSquared() < 1.0E-8F) {
                // Neither side is nearer: the elbow goes down.
                aside.set(0, 1, 0).fma(-blade.y, blade);
            }
            // Half of it at least, and no jolt where this begins.
            float wide = (CLEAR + angle * angle / CLEAR) / 2;
            aside.normalize((float) Math.sin(wide)).fma((float) Math.cos(wide), blade);
            shoulder.set(hand).fma(-length, aside);
            float how = 1 - angle / CLEAR;
            float down = UNDER * OwnArm.PIXEL * (1 - (1 - how) * (1 - how) * (1 + 2 * how));
            Vector3f under = new Vector3f(0, -1, 0).fma(aside.y, aside).normalize(down);
            shoulder.add(under);
            return OwnArm.of(shoulder, under.add(hand), blade, side, slim);
        }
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
