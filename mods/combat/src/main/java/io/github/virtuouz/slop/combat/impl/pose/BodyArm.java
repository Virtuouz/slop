package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import org.joml.Vector3f;

/**
 * An arm of the body as others see it. The fist stays where it was drawn, as far as the upper arm
 * can bring it there, and the elbow goes about where it would anyway.
 *
 * @param x 1 for the main hand's, -1 for the other's
 * @param shaft whether it holds the main hand's weapon, further down
 * @param both whether the other hand is sure to hold the main one's weapon
 */
record BodyArm(int x, boolean shaft, boolean both) implements Forearm.Holder {
    // How much it counts that the elbow stays where it would be.
    private static final double HOME = 1;
    // A fist so many pixels off is as bad as 1.
    private static final double OFF = 1.5;
    // How long a weapon is that both hands hold, from its grip to its tip, about.
    private static final float LONG = 21;
    // How much it counts that the wrist can hold the striking side where it is.
    private static final double WRIST = 6;
    // How much it counts that the elbow stays out of the chest.
    private static final double CHEST = 4;
    // How far an arm folds and stretches with ease, as the cosine between its two parts.
    private static final double FOLDED = -0.2;
    private static final double STRETCHED = 0.85;
    // How much it counts that it does.
    private static final double EASE = 6;
    // And how much more on a shaft.
    private static final double SHAFT = 10;

    @Override
    public Channel arm() {
        return x > 0 ? Channel.ARM : Channel.OTHER_ARM;
    }

    @Override
    public Channel weapon() {
        return x > 0 || shaft ? Channel.BLADE : Channel.OTHER_BLADE;
    }

    Channel hand() {
        return x > 0 ? Channel.HAND : Channel.OTHER_HAND;
    }

    private static Vector3f place(double[] pose, Channel channel) {
        int at = channel.at();
        return new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
    }

    @Override
    public Vector3f upper(double[] pose, Vector3f arm) {
        // On a shaft it follows from the main hand's.
        return shaft
                ? new Vector3f()
                : place(pose, hand()).sub(Skeleton.shoulder(pose, x)).fma(-Skeleton.LOWER, arm);
    }

    /** The arms of a pose whose hands are where these bring them. */
    static List<BodyArm> placed(double[] pose) {
        BodyArm main = new BodyArm(1, false, false);
        return pose[Channel.HOLD.at() + 2] > 0
                ? List.of(main)
                : List.of(main, new BodyArm(-1, false, false));
    }

    /** Where the upper arm of a pose points whose hand has its place already. */
    Vector3f drawn(double[] pose, Vector3f arm) {
        Vector3f round = new Vector3f();
        Vector3f upper = new Vector3f();
        for (int i = 0; i < 16; i++) {
            upper.set(upper(pose, arm)).sub(round).normalize();
            round.lerp(Bend.round(upper, arm), 0.7F);
        }
        return upper;
    }

    @Override
    public void place(double[] pose, Vector3f upper, Vector3f arm) {
        if (upper.lengthSquared() < 1.0E-8F) {
            return;
        }
        Vector3f hand =
                Skeleton.shoulder(pose, x)
                        .add(Bend.round(upper, arm))
                        .fma(Skeleton.ELBOW, upper)
                        .fma(Skeleton.LOWER, arm);
        int at = hand().at();
        pose[at] = hand.x;
        pose[at + 1] = hand.y;
        pose[at + 2] = hand.z;
    }

    @Override
    public Forearm.Bad bad(double[] pose) {
        Vector3f shoulder = Skeleton.shoulder(pose, x);
        // Away from the other shoulder.
        Vector3f out = Skeleton.shoulder(pose, -x).sub(shoulder).normalize(-1);
        Vector3f blade = Weapon.get(pose, weapon());
        if (!shaft) {
            Vector3f hand = place(pose, hand());
            Vector3f edge = new Weapon(weapon(), flat(), x).edge(pose);
            Vector3f natural = Skeleton.free(pose, x, hand);
            Vector3f way = hand.sub(shoulder);
            // From the other shoulder to the other hand, were this one at its own shoulder.
            Vector3f across =
                    new Vector3f(shoulder)
                            .sub(Skeleton.shoulder(pose, -x))
                            .fma(Shaft.of(pose, LONG, 1).other(), blade);
            return arm -> {
                Vector3f upper = new Vector3f(way).fma(-Skeleton.LOWER, arm);
                double off = (upper.length() - Skeleton.ELBOW) / OFF;
                double far =
                        both
                                ? beyond(
                                        new Vector3f(across)
                                                .fma(Skeleton.ELBOW, upper.normalize())
                                                .fma(Skeleton.LOWER, arm),
                                        blade)
                                : 0;
                double hard = wrist(upper.normalize(), arm, blade, edge).hard(90);
                return off * off
                        + SHAFT * far * far
                        + WRIST * hard * hard + bad(natural, upper, arm, out);
            };
        }
        // The main hand's arm is known by now.
        Vector3f main = place(pose, Channel.HAND);
        Vector3f mainArm = Weapon.get(pose, Channel.ARM);
        Vector3f mainShoulder = Skeleton.shoulder(pose, 1);
        Shaft held = Shaft.of(pose, LONG, 1);
        Vector3f natural = Skeleton.free(pose, x, new Vector3f(main).fma(held.other(), blade));
        return arm -> {
            BothArms both =
                    BothArms.of(mainShoulder, shoulder, mainArm, arm, main, held, blade);
            double off = (both.gap() + both.main().distance(main) / 2) / OFF;
            return off * off
                    + bad(natural, both.otherUpper(), arm, out)
                    + SHAFT * (bend(both.mainUpper(), mainArm) + bend(both.otherUpper(), arm));
        };
    }

    /**
     * How far an arm is from being able to have its hand somewhere and its forearm across a weapon.
     *
     * @param way from its shoulder to there
     */
    private static double beyond(Vector3f way, Vector3f blade) {
        double far = way.length();
        double along = Math.abs(way.dot(blade));
        double across = Math.sqrt(Math.max(0, far * far - along * along));
        double tilt = Math.min(Math.atan2(along, across), Math.toRadians(Forearm.TILTS));
        double most = along * Math.sin(tilt) + across * Math.cos(tilt);
        // Where its elbow is then, as far from the shoulder as the upper arm is long.
        double upper = Skeleton.ELBOW;
        double lower = Skeleton.LOWER;
        double needed = (far * far + lower * lower - upper * upper) / (2 * lower);
        return Math.max(0, needed - most + 0.3) + Math.max(0, 3.5 - far);
    }

    private Channel flat() {
        return x > 0 ? Channel.FLAT : Channel.OTHER_FLAT;
    }

    private Wrist wrist(Vector3f upper, Vector3f arm, Vector3f blade, Vector3f edge) {
        // As the model counts, all three the other way.
        Vector3f elbow = new Vector3f(upper).mul(-Skeleton.ELBOW);
        Vector3f fist = new Vector3f(elbow).fma(-Skeleton.LOWER, arm);
        return new Weapon.Arm(new Vector3f(), elbow, fist, -x, false).wrist(blade, edge);
    }

    private static double bad(
            Vector3f natural, Vector3f upper, Vector3f arm, Vector3f out) {
        double inside = Math.max(0, -upper.dot(out));
        double raised = Math.max(0, upper.y);
        return HOME * (1 - arm.dot(natural))
                + CHEST * inside * inside
                + raised * raised
                + bend(upper, arm);
    }

    private static double bend(Vector3f upper, Vector3f arm) {
        double along = upper.dot(arm);
        double off = Math.max(0, Math.max(FOLDED - along, 3 * (along - STRETCHED)));
        return EASE * off * off;
    }
}
