package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * An arm of the body as others see it. The fist stays where it was drawn, as far as the upper arm
 * can bring it there, and the elbow goes about where it would anyway.
 *
 * @param x 1 for the main hand's, -1 for the other's
 * @param shaft whether it holds the main hand's weapon, further down
 */
record BodyArm(int x, boolean shaft) implements Forearm.Holder {
    // How much it counts that the elbow stays where it would be.
    private static final double HOME = 1;
    // A fist so many pixels off is as bad as 1.
    private static final double OFF = 1.5;
    // How much it counts that the elbow stays out of the chest.
    private static final double CHEST = 4;
    // How far behind the main hand the other one is on a shaft, about.
    private static final float BEHIND = 6;

    @Override
    public Channel arm() {
        return x > 0 ? Channel.ARM : Channel.OTHER_ARM;
    }

    @Override
    public Channel weapon() {
        return x > 0 || shaft ? Channel.BLADE : Channel.OTHER_BLADE;
    }

    private Vector3f hand(double[] pose) {
        int at = (x > 0 || shaft ? Channel.HAND : Channel.OTHER_HAND).at();
        Vector3f hand = new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
        return shaft ? hand.fma(-BEHIND, Weapon.get(pose, weapon())) : hand;
    }

    @Override
    public Vector3f natural(double[] pose) {
        return Skeleton.free(pose, x, hand(pose));
    }

    @Override
    public Forearm.Bad bad(double[] pose) {
        Vector3f natural = natural(pose);
        Vector3f way = hand(pose).sub(Skeleton.shoulder(pose, x));
        return arm -> {
            Vector3f upper = new Vector3f(way).fma(-Skeleton.LOWER, arm);
            double off = (upper.length() - Skeleton.ELBOW) / OFF;
            double inside = Math.max(0, -x * upper.x / Skeleton.ELBOW);
            return HOME * (1 - arm.dot(natural)) + off * off + CHEST * inside * inside;
        };
    }
}
