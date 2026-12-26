package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * An arm in one's own view. Its elbow goes where the shoulder is, out of sight and away from the
 * eyes.
 *
 * @param x 1 for the main hand's, -1 for the other's
 * @param shaft whether it holds the main hand's weapon, further down
 */
record SeenArm(int x, boolean shaft) implements Forearm.Holder {
    // Where the shoulder is, as a pose counts.
    private static final Vector3f SHOULDER = new Vector3f(0.5F, -0.75F, 0.04F);
    // How much it counts that the arm comes from the shoulder.
    private static final double HOME = 2;
    // How much it counts that the arm stays out of the way of the eyes.
    private static final double SIGHT = 6;
    // How far behind the main hand the other one is on a shaft, about.
    private static final float BEHIND = 0.35F;
    // With the usual field of view, this is how far up, down and aside one sees.
    private static final double HIGH = 0.7;
    private static final double WIDE = 1.25;

    @Override
    public Channel arm() {
        return x > 0 ? Channel.VIEW_ARM : Channel.VIEW_OTHER_ARM;
    }

    @Override
    public Channel weapon() {
        return x > 0 || shaft ? Channel.VIEW_BLADE : Channel.VIEW_OTHER_BLADE;
    }

    private Vector3f hand(double[] pose) {
        int at = (x > 0 || shaft ? Channel.VIEW_HAND : Channel.VIEW_OTHER).at();
        Vector3f hand = new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
        return shaft ? hand.fma(-BEHIND, Weapon.get(pose, weapon())) : hand;
    }

    @Override
    public Vector3f natural(double[] pose) {
        return hand(pose).sub(SHOULDER.x * x, SHOULDER.y, SHOULDER.z).normalize();
    }

    @Override
    public Forearm.Bad bad(double[] pose) {
        Vector3f hand = hand(pose);
        Vector3f natural = natural(pose);
        return arm -> HOME * (1 - arm.dot(natural)) + SIGHT * inSight(hand, arm);
    }

    private static double inSight(Vector3f hand, Vector3f arm) {
        double sight = 0;
        for (int i = 1; i <= 6; i++) {
            Vector3f at = new Vector3f(hand).fma(-0.15F * i, arm);
            // Higher than the hand it is in the way, and near the eyes it is huge.
            double up = Math.max(0, at.y - hand.y);
            double near = Math.max(0, 0.6 - at.length());
            sight += 4 * up * up + 6 * near * near;
        }
        // The far end must be out of sight.
        Vector3f end = new Vector3f(hand).fma(-OwnView.LONG, arm);
        if (end.z > 0) {
            double in = Math.min(HIGH * end.z - Math.abs(end.y), WIDE * end.z - Math.abs(end.x));
            sight += 4 * Math.max(0, in + 0.1);
        }
        return sight;
    }
}
