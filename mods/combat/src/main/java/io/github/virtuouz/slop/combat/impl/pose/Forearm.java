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

    // The last part of that comes ever more slowly.
    private static final double SOFT = 14;
    private final Holder holder;
    private final Around around;

    /** An arm and what it holds. */
    interface Holder {
        /** What says where the forearm points. */
        Channel arm();

        /** What says where the weapon points. */
        Channel weapon();

        /** Where the forearm of a pose would point, were there no weapon. */
        Vector3f natural(double[] pose);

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

    private Forearm(Holder holder, Around around) {
        this.holder = holder;
        this.around = around;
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
        for (Holder holder : holders(stance)) {
            Curve weapon = curves.get(holder.weapon());
            if (weapon != null) {
                Vector3f before = Weapon.get(stance, holder.arm());
                all.add(
                        new Forearm(
                                holder,
                                new Around(
                                        weapon,
                                        before,
                                        (time, at, side, bad) -> {
                                            fill(holder, poses.apply(time), at, side, bad);
                                            return 1;
                                        })));
            }
        }
        return all;
    }

    private static void fill(
            Holder holder, double[] pose, Vector3f blade, Vector3f side, double[] bad) {
        Bad how = holder.bad(pose);
        Vector3f natural = holder.natural(pose);
        for (int k = 0; k < bad.length; k++) {
            bad[k] = how.of(along(natural, blade, Around.turned(side, blade, Around.angle(k))));
        }
    }

    /** Turns the arm of a pose whose weapon is there already as it is at that time. */
    void write(double time, double[] pose) {
        write(holder, pose, around.at(time, Weapon.get(pose, holder.weapon())));
    }

    private static void write(Holder holder, double[] pose, Vector3f side) {
        Vector3f blade = Weapon.get(pose, holder.weapon());
        Vector3f along = along(holder.natural(pose), blade, side);
        int at = holder.arm().at();
        pose[at] = along.x;
        pose[at + 1] = along.y;
        pose[at + 2] = along.z;
    }

    /** The same for a still pose. */
    static void hold(double[] pose) {
        for (Holder holder : holders(pose)) {
            Vector3f blade = Weapon.get(pose, holder.weapon());
            Vector3f side = Weapon.square(holder.natural(pose), blade);
            double[] bad = new double[Around.SIDES];
            fill(holder, pose, blade, side, bad);
            int best = 0;
            for (int k = 1; k < bad.length; k++) {
                best = bad[k] < bad[best] ? k : best;
            }
            write(holder, pose, Around.turned(side, blade, Around.angle(best)));
        }
    }

    /**
     * Where the forearm points.
     *
     * @param natural where it would, were there no weapon
     * @param side on which side of the weapon, across from it
     */
    private static Vector3f along(Vector3f natural, Vector3f blade, Vector3f side) {
        double tilt = tilt(Math.toDegrees(Math.asin(Math.clamp(natural.dot(blade), -1, 1))));
        double angle = Math.toRadians(tilt);
        return new Vector3f(side)
                .mul((float) Math.cos(angle))
                .fma((float) Math.sin(angle), blade);
    }

    /** What is left of a tilt that a fist can't do as far. */
    private static double tilt(double wanted) {
        double free = TILTS - SOFT;
        double over = Math.abs(wanted) - free;
        return over <= 0
                ? wanted
                : Math.signum(wanted) * (free + SOFT * (1 - Math.exp(-over / SOFT)));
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
