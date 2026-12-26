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
    // How far an arm folds with ease, as the cosine between its two parts.
    private static final double FOLDS = -0.2;
    // How much it counts that the forearm needn't turn about itself.
    private static final double WRIST = 3;
    // How much it counts that the elbow stays out of the chest and doesn't fold too far.
    private static final double CHEST = 4;
    // How long a weapon is that both hands hold, from its grip to its tip, about.
    private static final float LONG = 21;

    @Override
    public Channel arm() {
        return x > 0 ? Channel.ARM : Channel.OTHER_ARM;
    }

    @Override
    public Channel weapon() {
        return x > 0 || shaft ? Channel.BLADE : Channel.OTHER_BLADE;
    }

    private Vector3f hand(double[] pose) {
        if (shaft) {
            // The main hand's forearm is known by now. This is where the hand would be if the upper
            // arms had no length, which they share between them.
            Vector3f main = Weapon.get(pose, Channel.ARM);
            return behind(pose, Skeleton.shoulder(pose, 1).fma(Skeleton.LOWER, main));
        }
        int at = (x > 0 ? Channel.HAND : Channel.OTHER_HAND).at();
        return new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
    }

    /** Where on the shaft the other hand is. */
    private static Vector3f behind(double[] pose, Vector3f main) {
        return main.fma(Shaft.of(pose, LONG, 1).other(), Weapon.get(pose, Channel.BLADE));
    }

    @Override
    public Forearm.Bad bad(double[] pose) {
        Vector3f natural = Skeleton.free(pose, x, hand(pose));
        Vector3f way = hand(pose).sub(Skeleton.shoulder(pose, x));
        Vector3f blade = Weapon.get(pose, weapon());
        return arm -> {
            Vector3f upper = new Vector3f(way).fma(-Skeleton.LOWER, arm);
            // Two on a shaft bring their hands together from anywhere within two upper arms.
            double far = upper.length() - (shaft ? 1.7 : 1) * Skeleton.ELBOW;
            double off = (shaft ? Math.max(0, far) : far) / OFF;
            double inside = Math.max(0, -x * upper.x / Skeleton.ELBOW);
            double raised = Math.max(0, upper.y / Skeleton.ELBOW);
            // At ease the thumb, which is on the weapon's side, is away from the upper arm.
            Vector3f bent = new Vector3f(upper).fma(-upper.dot(arm), arm).div(Skeleton.ELBOW);
            double turned = Math.max(0, 0.2 + Weapon.square(blade, arm).dot(bent));
            double folded = Math.max(0, FOLDS - upper.normalize().dot(arm)) / (1 + FOLDS);
            return HOME * (1 - arm.dot(natural))
                    + off * off
                    + CHEST * (inside * inside + folded * folded)
                    + raised * raised
                    + WRIST * turned * turned;
        };
    }
}
