package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/**
 * Which side of a weapon leads. A weapon's picture runs from the grip at the lower left to the tip
 * at the upper right, and what strikes is on its lower right side: a hammer's face, a curved
 * blade's edge.
 *
 * <p>A drawn movement only says where the weapon points. The side that strikes goes ahead where the
 * weapon is fast. In between it is where the hand that holds it has it easy, and it gets from the
 * one to the other as slowly as there is time for. All that is weighed against each other for the
 * whole movement at once, so the hand turns for the next strike while the last one still slows.
 */
public final class Edge {
    private static final double STEP = 0.5;
    // As fast as this, in radians a tick, the way alone says which side leads.
    private static final double FAST = 0.75;
    // Slower than this it says nothing.
    private static final double SLOW = 0.03;
    // A strike begins slowly, but with the right side ahead.
    private static final double BEGINS = 0.65;
    // After a hit it matters this much as during the strike.
    private static final double AFTER = 0.25;
    // How much it counts that the striking side leads, against a wrist at its limits.
    private static final double LEADS = 25;
    // The directions to choose from, around the blade.
    private static final int SIDES = 48;
    // Nothing turns further than this many of them within a step.
    private static final int FAR = 8;
    // Turning so many degrees a tick is as bad as a wrist at its limits.
    private static final double TURNS = 25;

    private final Weapon weapon;
    private final double from;
    private final Vector3f[] sides;
    private final double[] angles;

    /** What holds a weapon at some time, see {@link Weapon#arm}. */
    interface Holds {
        Weapon.Arm at(double time);
    }

    /**
     * @param blade where the weapon points
     * @param holds the arm that has it
     * @param stance where its striking side points before
     * @param attacks what the weapon does. What it does before the first strike says nothing
     */
    Edge(Weapon weapon, Curve blade, Holds holds, Vector3f stance, List<Way.Started> attacks) {
        this.weapon = weapon;
        from = blade.first();
        int count = (int) Math.ceil((blade.last() - from) / STEP) + 1;
        sides = new Vector3f[count];
        double[][] bad = new double[count][SIDES];
        double[] much = new double[count];
        // A side that is carried along with the blade without turning about it, to count from.
        Vector3f side = stance;
        double strikes = attacks.getFirst().strike();
        for (int i = 0; i < count; i++) {
            double time = from + i * STEP;
            Vector3f at = pointing(blade, time);
            side = Weapon.square(side, at);
            sides[i] = side;
            Vector3f way =
                    pointing(blade, time + STEP / 2)
                            .sub(pointing(blade, time - STEP / 2))
                            .div((float) STEP);
            double pace = way.length();
            boolean still = time <= strikes && pace < SLOW;
            Vector3f across = new Vector3f(at).cross(side);
            double ahead = still ? 0 : Math.atan2(way.dot(across), way.dot(side));
            much[i] = still ? 1 : time <= strikes ? 0 : Math.min(1, pace * pace / FAST / FAST);
            if (!still && time > strikes) {
                boolean strike = attacks.stream().anyMatch(attack -> attack.strikes(time));
                much[i] = strike ? Math.max(much[i], BEGINS) : much[i] * AFTER;
            }
            Weapon.Arm arm = holds.at(time);
            for (int k = 0; k < SIDES; k++) {
                double angle = 2 * Math.PI * k / SIDES;
                double off = Math.cos(angle - ahead);
                bad[i][k] = LEADS * much[i] * (1 - off);
                double hard = arm.wrist(at, turned(side, at, angle)).hard(90);
                bad[i][k] += hard * hard;
            }
        }
        angles = smooth(best(bad), much, 1.2 / STEP);
    }

    private static Vector3f turned(Vector3f side, Vector3f blade, double angle) {
        return new Vector3f(side).rotateAxis((float) angle, blade.x, blade.y, blade.z);
    }

    /** The way through all times that is least bad, turning included. */
    private static double[] best(double[][] bad) {
        double[] turning = new double[FAR + 1];
        for (int k = 0; k <= FAR; k++) {
            double degrees = 360.0 * k / SIDES / STEP / TURNS;
            turning[k] = degrees * degrees * STEP;
        }
        int count = bad.length;
        int[][] came = new int[count][SIDES];
        double[] sum = bad[0].clone();
        for (int i = 1; i < count; i++) {
            double[] next = new double[SIDES];
            for (int k = 0; k < SIDES; k++) {
                double least = Double.POSITIVE_INFINITY;
                for (int by = -FAR; by <= FAR; by++) {
                    int m = Math.floorMod(k - by, SIDES);
                    double here = sum[m] + turning[Math.abs(by)];
                    if (here < least) {
                        least = here;
                        came[i][k] = m;
                    }
                }
                next[k] = least + bad[i][k] * STEP;
            }
            sum = next;
        }
        int k = 0;
        for (int m = 1; m < SIDES; m++) {
            k = sum[m] < sum[k] ? m : k;
        }
        double[] angles = new double[count];
        int[] chosen = new int[count];
        for (int i = count - 1; i >= 0; i--) {
            chosen[i] = k;
            k = came[i][k];
        }
        double angle = 2 * Math.PI * chosen[0] / SIDES;
        for (int i = 0; i < count; i++) {
            angle += Math.IEEEremainder(2 * Math.PI * chosen[i] / SIDES - angle, 2 * Math.PI);
            angles[i] = angle;
        }
        return angles;
    }

    private static double[] smooth(double[] raw, double[] much, double wide) {
        double[] smooth = new double[raw.length];
        int far = (int) Math.ceil(3.5 * wide);
        for (int i = 0; i < raw.length; i++) {
            double sum = 0;
            double all = 0;
            for (int k = Math.max(0, i - far); k <= Math.min(raw.length - 1, i + far); k++) {
                double off = (k - i) / wide;
                double counts = (much[k] + 0.15) * Math.exp(-off * off / 2);
                sum += counts * raw[k];
                all += counts;
            }
            smooth[i] = sum / all;
        }
        return smooth;
    }

    private static Vector3f pointing(Curve blade, double time) {
        return new Vector3f(
                        (float) blade.at(time, 0),
                        (float) blade.at(time, 1),
                        (float) blade.at(time, 2))
                .normalize();
    }

    /** Turns the weapon of a pose, whose blade is there already, as it is at that time. */
    void write(double time, double[] pose) {
        double at = Math.clamp((time - from) / STEP, 0.0, angles.length - 1.0);
        int i = Math.clamp((int) Math.round(at), 1, angles.length - 2);
        Vector3f blade = weapon.blade(pose);
        Vector3f edge = new Vector3f();
        // Smoothly over the three nearest.
        double u = at - i;
        double[] parts = {(0.5 - u) * (0.5 - u) / 2, 0.75 - u * u, (0.5 + u) * (0.5 + u) / 2};
        double angle = 0;
        for (int k = 0; k < 3; k++) {
            edge.fma((float) parts[k], sides[i - 1 + k]);
            angle += parts[k] * angles[i - 1 + k];
        }
        edge = Weapon.square(edge, blade).rotateAxis((float) angle, blade.x, blade.y, blade.z);
        weapon.write(pose, blade, edge);
    }

    /**
     * Where the striking side points, for x to the right, y up and z back.
     *
     * @param flat where the picture's front faces
     */
    public static Vector3f of(Vector3f blade, Vector3f flat) {
        return new Vector3f(blade).cross(flat).normalize();
    }

    /**
     * Poses are mirrored for a left hand, but the picture in it isn't: to lead with the same side,
     * it shows its back.
     */
    static Vector3f inHand(Vector3f flat, int side) {
        return side < 0 ? flat.negate() : flat;
    }

    /**
     * A still pose whose blade points elsewhere than in the pose it comes from keeps the striking
     * side where it was.
     *
     * @param given what the pose says itself
     */
    static void keep(double[] pose, double[] from, Map<Channel, double[]> given) {
        for (Weapon weapon : Weapon.ALL) {
            if (given.containsKey(weapon.blade()) && !given.containsKey(weapon.flat())) {
                Vector3f blade = weapon.blade(pose);
                weapon.write(pose, blade, Weapon.square(weapon.edge(from), blade));
            }
        }
    }
}
