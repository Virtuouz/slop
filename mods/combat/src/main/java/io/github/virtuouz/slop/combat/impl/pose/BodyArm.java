package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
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
    // How long a weapon is that both hands hold, from its grip to its tip, about.
    private static final float LONG = 21;
    // How much it counts that the forearm needn't turn about itself.
    private static final double WRIST = 8;
    // How much it counts that the elbow stays out of the chest.
    private static final double CHEST = 4;
    // How much it counts that a strike has the arm behind it.
    private static final double BEHIND = 6;
    // How far an arm folds and stretches with ease, as the cosine between its two parts.
    private static final double FOLDED = -0.2;
    private static final double STRETCHED = 0.85;
    // How much it counts that it does.
    private static final double EASE = 6;
    // And how much more on a shaft.
    private static final double SHAFT = 4;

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
        BodyArm main = new BodyArm(1, false);
        return pose[Channel.HOLD.at() + 2] > 0
                ? List.of(main)
                : List.of(main, new BodyArm(-1, false));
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
    public double behind() {
        // Two arms can't both be there.
        return shaft ? 0 : BEHIND;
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
        Vector3f blade = Weapon.get(pose, weapon());
        if (!shaft) {
            Vector3f hand = place(pose, hand());
            Vector3f natural = Skeleton.free(pose, x, hand);
            Vector3f way = hand.sub(shoulder);
            return arm -> {
                Vector3f upper = new Vector3f(way).fma(-Skeleton.LOWER, arm);
                double off = (upper.length() - Skeleton.ELBOW) / OFF;
                return off * off + bad(natural, blade, upper.normalize(), arm, x);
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
                    + bad(natural, blade, both.otherUpper(), arm, x)
                    + SHAFT * (bend(both.mainUpper(), mainArm) + bend(both.otherUpper(), arm));
        };
    }

    private static double bad(
            Vector3f natural, Vector3f blade, Vector3f upper, Vector3f arm, int x) {
        double inside = Math.max(0, -x * upper.x);
        double raised = Math.max(0, upper.y);
        // At ease the thumb, which is on the weapon's side, is away from the upper arm.
        Vector3f bent = new Vector3f(upper).fma(-upper.dot(arm), arm);
        double turned = Math.max(0, 0.2 + Weapon.square(blade, arm).dot(bent));
        return HOME * (1 - arm.dot(natural))
                + CHEST * inside * inside
                + raised * raised
                + WRIST * turned * turned
                + bend(upper, arm);
    }

    private static double bend(Vector3f upper, Vector3f arm) {
        double along = upper.dot(arm);
        double off = Math.max(0, Math.max(FOLDED - along, 3 * (along - STRETCHED)));
        return EASE * off * off;
    }
}
