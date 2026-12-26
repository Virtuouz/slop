package io.github.virtuouz.slop.combat.impl.pose;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleFunction;
import org.joml.Vector3f;

/**
 * How an arm holds a weapon. A fist is a closed block that can't open its fingers
 * to let a weapon tip forward, so the weapon stays across the forearm, give or take what a wrist
 * does. Where a movement needs it to point elsewhere, the whole arm turns with it.
 *
 * <p>On which side of the weapon the elbow then goes is chosen for the whole movement at once, so
 * that the arm doesn't whirl around.
 */
final class Forearm {
    /** So far a weapon tilts in the fist from standing square to the forearm, in degrees. */
    static final double TILTS = 28;

    private static final int TRIES = 9;

    private final Holder holder;
    private final Around around;
    // How far the weapon tilts in the fist at every step.
    private final double[] tilts;

    /** An arm and what it holds. */
    interface Holder {
        /** What says where the forearm points. */
        Channel arm();

        /** What says where the weapon points. */
        Channel weapon();

        /** How bad other ways to point are in a pose. */
        Bad bad(double[] pose);
    }

    /** How bad it is for a forearm to point somewhere. */
    interface Bad {
        double of(Vector3f arm);
    }

    /** All arms that hold something in a pose. */
    private static List<Holder> holders(double[] pose) {
        boolean shaft = pose[Channel.HOLD.at() + 2] > 0;
        return List.of(
                new BodyArm(1, false),
                new BodyArm(-1, shaft),
                new SeenArm(1, false),
                new SeenArm(-1, shaft));
    }

    /** Plans the arm for a whole movement. */
    private Forearm(
            Holder holder, Curve weapon, DoubleFunction<double[]> poses, Vector3f before) {
        this.holder = holder;
        around =
                new Around(
                        weapon,
                        before,
                        (time, at, side, bad) -> {
                            Bad how = holder.bad(poses.apply(time));
                            for (int k = 0; k < bad.length; k++) {
                                Vector3f one = Around.turned(side, at, Around.angle(k));
                                bad[k] = how.of(along(one, at, tilt(how, one, at)));
                            }
                            return 1;
                        });
        tilts = new double[around.steps()];
        for (int i = 0; i < tilts.length; i++) {
            double time = around.time(i);
            Vector3f blade = Around.pointing(weapon, time);
            tilts[i] = tilt(holder.bad(poses.apply(time)), around.at(i, blade), blade);
        }
    }

    /**
     * The arms of a movement.
     *
     * @param curves how the weapons move
     * @param poses the whole pose at some time
     * @param stance the pose before
     */
    static List<Forearm> all(
            Map<Channel, Curve> curves, DoubleFunction<double[]> poses, double[] stance) {
        List<Forearm> all = new ArrayList<>();
        // An arm may depend on the ones before it.
        DoubleFunction<double[]> known =
                time -> {
                    double[] pose = poses.apply(time);
                    all.forEach(arm -> arm.write(time, pose));
                    return pose;
                };
        for (Holder holder : holders(stance)) {
            Curve weapon = curves.get(holder.weapon());
            if (weapon != null) {
                all.add(new Forearm(holder, weapon, known, Weapon.get(stance, holder.arm())));
            }
        }
        return all;
    }

    /** Turns the arm of a pose whose weapon is there already as it is at that time. */
    void write(double time, double[] pose) {
        Vector3f blade = Weapon.get(pose, holder.weapon());
        double tilt = around.blend(time, (step, part) -> tilts[step]);
        write(pose, along(around.at(time, blade), blade, tilt), holder);
    }

    private static void write(double[] pose, Vector3f arm, Holder holder) {
        int at = holder.arm().at();
        pose[at] = arm.x;
        pose[at + 1] = arm.y;
        pose[at + 2] = arm.z;
    }

    /** The same for a still pose. */
    static void hold(double[] pose) {
        for (Holder holder : holders(pose)) {
            Vector3f blade = Weapon.get(pose, holder.weapon());
            Vector3f side = Weapon.square(new Vector3f(0, 1, 0), blade);
            Bad how = holder.bad(pose);
            double least = Double.POSITIVE_INFINITY;
            Vector3f best = side;
            for (int k = 0; k < Around.SIDES; k++) {
                Vector3f one = Around.turned(side, blade, Around.angle(k));
                Vector3f arm = along(one, blade, tilt(how, one, blade));
                double bad = how.of(arm);
                if (bad < least) {
                    least = bad;
                    best = arm;
                }
            }
            write(pose, best, holder);
        }
    }

    /**
     * Where the forearm points.
     *
     * @param side on which side of the weapon, across from it
     * @param tilt how far the weapon tilts in the fist, in degrees
     */
    private static Vector3f along(Vector3f side, Vector3f blade, double tilt) {
        double angle = Math.toRadians(tilt);
        return new Vector3f(side)
                .mul((float) Math.cos(angle))
                .fma((float) Math.sin(angle), blade);
    }

    /**
     * How far the weapon best tilts in the fist. All that is good has a say, so that it never jumps
     * from one to another.
     */
    private static double tilt(Bad how, Vector3f side, Vector3f blade) {
        double[] bad = new double[TRIES];
        double least = Double.POSITIVE_INFINITY;
        for (int i = 0; i < TRIES; i++) {
            bad[i] = how.of(along(side, blade, tried(i)));
            least = Math.min(least, bad[i]);
        }
        double sum = 0;
        double all = 0;
        for (int i = 0; i < TRIES; i++) {
            double say = Math.exp(4 * (least - bad[i]));
            sum += say * tried(i);
            all += say;
        }
        return sum / all;
    }

    private static double tried(int i) {
        return TILTS * (2.0 * i / (TRIES - 1) - 1);
    }

    /**
     * An arm as near to a wanted one as the fist allows. Whatever is added to a movement, such as
     * the sway of walking, comes through here.
     */
    static Vector3f held(Vector3f wanted, Vector3f blade) {
        double tilt = Math.toDegrees(Math.asin(Math.clamp(wanted.dot(blade), -1, 1)));
        if (Math.abs(tilt) <= TILTS) {
            return wanted;
        }
        double angle = Math.toRadians(Math.copySign(TILTS, tilt));
        return Weapon.square(wanted, blade)
                .mul((float) Math.cos(angle))
                .fma((float) Math.sin(angle), blade);
    }
}
