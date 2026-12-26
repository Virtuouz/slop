package io.github.virtuouz.slop.combat.impl.pose;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleFunction;
import org.joml.Vector3f;

/**
 * How an arm in one's own view holds a weapon. A fist is a closed block that can't open its fingers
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
    private static final double LET_GO = 0.01;
    // How much it counts that a movement begins with the arm of the stance.
    private static final double STANCE = 200;

    private final SeenArm seen;
    private final Around around;
    // How far the weapon tilts in the fist at every step.
    private final double[] tilts;

    /** How bad it is for a forearm to point somewhere. */
    interface Bad {
        double of(Vector3f arm);
    }

    /**
     * Plans the arm for a whole movement.
     *
     * @param first whether the movement comes out of the stance
     */
    private Forearm(
            SeenArm seen,
            Curve weapon,
            DoubleFunction<double[]> poses,
            double[] stance,
            boolean first) {
        this.seen = seen;
        Vector3f before = Weapon.get(stance, seen.arm());
        around =
                new Around(
                        weapon,
                        before,
                        (time, at, side, bad) -> {
                            Bad how = seen.bad(poses.apply(time));
                            boolean start = first && time < weapon.first() + 0.1;
                            for (int k = 0; k < bad.length; k++) {
                                Vector3f one = Around.turned(side, at, Around.angle(k));
                                Vector3f arm = along(one, at, tilt(how, one, at));
                                bad[k] = how.of(arm);
                                bad[k] += start ? STANCE * (1 - arm.dot(before)) : 0;
                            }
                            return 1;
                        });
        tilts = new double[around.steps()];
        for (int i = 0; i < tilts.length; i++) {
            double time = around.time(i);
            Vector3f blade = Around.pointing(weapon, time);
            tilts[i] = tilt(seen.bad(poses.apply(time)), around.at(i, blade), blade);
        }
    }

    /**
     * Keeps a hand that has let go of a weapon for two apart from one that never had it: what it
     * holds decides how its arm is worked out, which mustn't change during a movement.
     *
     * @param like a pose of the same movement
     */
    static void keepHold(double[] pose, double[] like) {
        int at = Channel.HOLD.at() + 2;
        if (like[at] > 0) {
            pose[at] = Math.max(pose[at], LET_GO);
        }
    }

    /** Both arms, where they hold something. */
    static List<SeenArm> arms(double[] pose) {
        boolean shaft = pose[Channel.HOLD.at() + 2] > 0;
        return List.of(new SeenArm(1, false), new SeenArm(-1, shaft));
    }

    /**
     * The arms of a movement.
     *
     * @param curves how the weapons move
     * @param poses the whole pose at some time
     * @param stance the pose before
     * @param first whether the movement comes out of it
     */
    static List<Forearm> all(
            Map<Channel, Curve> curves,
            DoubleFunction<double[]> poses,
            double[] stance,
            boolean first) {
        List<Forearm> all = new ArrayList<>();
        for (SeenArm arm : arms(stance)) {
            Curve weapon = curves.get(arm.weapon());
            if (weapon != null) {
                all.add(new Forearm(arm, weapon, poses, stance, first));
            }
        }
        return all;
    }

    /** Turns the arm of a pose whose weapon is there already as it is at that time. */
    void write(double time, double[] pose) {
        Vector3f blade = Weapon.get(pose, seen.weapon());
        double tilt = around.blend(time, (step, part) -> tilts[step]);
        Weapon.put(pose, seen.arm(), along(around.at(time, blade), blade, tilt));
    }

    /** The same for a still pose. */
    static void hold(double[] pose) {
        for (SeenArm seen : arms(pose)) {
            Vector3f blade = Weapon.get(pose, seen.weapon());
            Vector3f side = Weapon.square(new Vector3f(0, 1, 0), blade);
            Bad how = seen.bad(pose);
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
            Weapon.put(pose, seen.arm(), best);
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
        return new Vector3f(side).mul((float) Math.cos(angle)).fma((float) Math.sin(angle), blade);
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
