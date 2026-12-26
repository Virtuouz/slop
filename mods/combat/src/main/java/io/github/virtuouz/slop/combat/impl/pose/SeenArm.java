package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * An arm in one's own view. Its elbow goes where the shoulder is, out of sight and away from the
 * eyes.
 *
 * @param x 1 for the main hand's, -1 for the other's
 * @param shaft whether it holds the main hand's weapon, further down
 */
record SeenArm(int x, boolean shaft) {
    // Where the shoulder is, as a pose counts.
    private static final Vector3f SHOULDER = new Vector3f(0.5F, -0.75F, 0.04F);
    // How far the elbow is from the fist.
    private static final float FOREARM = 0.5F;
    // How far the elbow gets across the body: to the breastbone, which is a little further than the
    // eyes' middle, as the chest is turned in a blow.
    private static final double BREASTBONE = -0.1;
    // How far beyond the fist an arm leaves the picture, as a part of how far away it is. More, and
    // it seems to be somebody else's.
    private static final double BEYOND = 0.1;
    // The highest place at the picture's edge where an arm comes in, counted the same way.
    private static final double LOW = -0.3;
    // How much further from the eyes than the fist an elbow may be.
    private static final double AHEAD = 0.2;
    // How far below the fist an elbow is at least.
    private static final double BELOW = 0.1;
    // Where a fist is so far below the eyes that not even its upper side shows.
    private static final double UNSEEN = 0.85;
    // How much further down nothing of a level arm shows either.
    private static final double DEEP = 0.2;
    // How far an elbow may rise from there, or go away from the eyes.
    private static final double HIDDEN = 0.06;
    // How much it counts that the elbow stays on its own side.
    private static final double SIDE = 160;
    // How much it counts that the arm comes from the shoulder.
    private static final double HOME = 2;
    // How much it counts that the arm stays out of the way of the eyes.
    private static final double SIGHT = 6;
    // How far behind the main hand the other one is on a shaft: a short weapon's and a long one's.
    private static final float[] BEHIND = {0.38F, 0.54F};
    // With the usual field of view, this is how far up, down and aside one sees.
    private static final double HIGH = 0.7;
    private static final double WIDE = 1.25;

    /** What says where the forearm points. */
    Channel arm() {
        return x > 0 ? Channel.VIEW_ARM : Channel.VIEW_OTHER_ARM;
    }

    /** What says where the weapon points. */
    Channel weapon() {
        return x > 0 || shaft ? Channel.VIEW_BLADE : Channel.VIEW_OTHER_BLADE;
    }

    private Vector3f hand(double[] pose, float behind) {
        int at = (x > 0 || shaft ? Channel.VIEW_HAND : Channel.VIEW_OTHER).at();
        Vector3f hand = new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
        hand.fma(-behind, Weapon.get(pose, weapon()));
        if (shaft) {
            // It may have let go, or be on its way.
            int free = Channel.VIEW_OTHER.at();
            float off = 1 - (float) Math.clamp(pose[Channel.HOLD.at() + 2], 0.0, 1.0);
            hand.lerp(
                    new Vector3f(
                            (float) pose[free], (float) pose[free + 1], (float) pose[free + 2]),
                    off);
        }
        return hand;
    }

    /** How bad each way to point is in a pose. */
    Forearm.Bad bad(double[] pose) {
        if (!shaft) {
            return bad(hand(pose, 0));
        }
        Forearm.Bad near = bad(hand(pose, BEHIND[0]));
        Forearm.Bad far = bad(hand(pose, BEHIND[1]));
        return arm -> (near.of(arm) + far.of(arm)) / 2;
    }

    private Forearm.Bad bad(Vector3f hand) {
        Vector3f natural =
                new Vector3f(hand).sub(SHOULDER.x * x, SHOULDER.y, SHOULDER.z).normalize();
        return arm ->
                HOME * (1 - arm.dot(natural))
                        + SIGHT * inSight(hand, arm)
                        + SIDE * strays(x, hand, arm);
    }

    /**
     * How far an elbow is where no elbow of that arm can be, or where it seems to be somebody
     * else's: beyond the breastbone, further away than the fist, as high as it, or so that the arm
     * comes into the picture from the wrong side or from too far up. 0 if it is fine.
     *
     * @param x 1 for a right arm, -1 for a left one
     */
    static double strays(int x, Vector3f hand, Vector3f arm) {
        // Below the picture nobody sees the arm, if it neither rises from there nor goes away from
        // the eyes, which brings its end into the picture.
        if (-hand.y > UNSEEN * hand.z) {
            // Just below, the sleeve still shows if the arm lies level.
            double deep = Math.clamp((-hand.y / hand.z - UNSEEN) / DEEP, 0, 1);
            double low = BELOW - (BELOW + HIDDEN) * deep;
            return Math.max(0, low - FOREARM * arm.y) + Math.max(0, -FOREARM * arm.z - HIDDEN);
        }
        double across = BREASTBONE - x * (hand.x - FOREARM * arm.x);
        // At the picture's lower edge nobody sees where the arm goes from there.
        double room = Math.clamp(HIGH * hand.z + hand.y, 0, BELOW);
        double ahead = (-FOREARM * arm.z - AHEAD) * room / BELOW;
        double high = room - FOREARM * arm.y;
        return Math.max(0, across) + Math.max(0, ahead) + Math.max(0, high) + enters(x, hand, arm);
    }

    /** The same for where the arm comes into the picture. */
    private static double enters(int x, Vector3f hand, Vector3f arm) {
        double from = x * hand.x / hand.z;
        for (float far = 0.05F; far <= OwnView.LONG; far += 0.05F) {
            Vector3f at = new Vector3f(hand).fma(-far, arm);
            double z = Math.max(at.z, 0.1);
            double side = x * at.x / z;
            double up = at.y / z;
            if (up < -HIGH || Math.abs(side) > WIDE || at.z < 0.1) {
                return Math.max(0, from - side - BEYOND) + Math.max(0, up - LOW);
            }
        }
        return 0;
    }

    private static double inSight(Vector3f hand, Vector3f arm) {
        double sight = 0;
        for (int i = 1; i <= 6; i++) {
            Vector3f at = new Vector3f(hand).fma(-0.15F * i, arm);
            // Higher than the hand it is in the way, and near the eyes it is huge.
            double up = Math.max(0, at.y - hand.y);
            double near = Math.max(0, 0.8 - at.length());
            sight += 4 * up * up + 8 * near * near;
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
