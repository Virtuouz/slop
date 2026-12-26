package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The way a forearm goes in one's own view while its weapon goes its own: with as little turning as
 * the closed fist and the elbow allow, and most of that while the weapon turns too. An arm that
 * swings out and back while the weapon hardly moves looks broken.
 */
final class ArmWay {
    static final double STEP = 0.5;
    // The directions to choose from: around the blade, and how far the weapon tilts in the fist.
    private static final int SIDES = 48;
    private static final int TILTS = 5;
    // Nothing turns further than this many sides within a step.
    private static final int FAR = 7;
    // Turning so many degrees a tick is as bad as 1, and a part of the weapon's own turning more.
    private static final double TURNS = 20;
    private static final double ALONG = 0.2;
    // How far the way is smoothed, in steps, and how often.
    private static final double[] SMOOTH = {1.4, 1.2, 1, 0.8};

    // How far a step gives way to what is bad there at a time, and at most.
    private static final float LITTLE = 0.02F;
    private static final float GIVES = 0.004F;
    private static final float MOST = 0.12F;

    // An arm that is stopped goes on so much of its speed for a step.
    private static final double KEEPS = 0.5;

    private final double from;
    private final Vector3f[] arms;

    /** One step of the way. */
    record Moment(Vector3f blade, Forearm.Bad bad) {}

    /** What is known of the way at some step, counted from 0. */
    interface Moments {
        Moment at(int step);
    }

    /** Where the arm has to be at a step, or null where it is free. */
    interface Fixed {
        @Nullable
        Vector3f at(int step);
    }

    /**
     * @param from when it starts
     * @param first any direction the arm may have at the start, to count from
     */
    ArmWay(double from, int count, Vector3f first, Moments moments, Fixed fixed) {
        this.from = from;
        Moment[] all = new Moment[count];
        Vector3f[] pins = new Vector3f[count];
        for (int i = 0; i < count; i++) {
            all[i] = moments.at(i);
            pins[i] = fixed.at(i);
        }
        arms = best(all, pins, first);
        for (double wide : SMOOTH) {
            better(all, pins);
            smooth(all, pins, wide);
        }
    }

    private ArmWay(double from, Vector3f[] arms) {
        this.from = from;
        this.arms = arms;
    }

    /** An arm as it is in poses that follow each other by a step, the first at 0. */
    static ArmWay along(double[][] poses, Channel arm) {
        Vector3f[] all = new Vector3f[poses.length];
        for (int i = 0; i < all.length; i++) {
            all[i] = Weapon.get(poses[i], arm);
        }
        return new ArmWay(0, all);
    }

    /**
     * How an arm gets out of a movement that was broken off and into another, from 0 on.
     *
     * @param was the pose of the old one, and how it would have gone on a moment later
     * @param little how much later that is
     * @param poses the poses between, by steps, whose arms don't count yet
     * @param next the new movement's at the same times, where the arm ends up
     */
    static ArmWay between(
            SeenArm seen, double[][] was, double little, double[][] poses, double[][] next) {
        Vector3f before = Weapon.get(was[0], seen.arm());
        Vector3f pace = Weapon.get(was[1], seen.arm()).sub(before).mul((float) (KEEPS * STEP / little));
        Vector3f after = new Vector3f(before).add(pace).normalize();
        int last = poses.length - 2;
        return new ArmWay(
                0,
                poses.length,
                before,
                step ->
                        new Moment(Weapon.get(poses[step], seen.weapon()), seen.bad(poses[step])),
                step -> {
                    if (step == 0) {
                        return before;
                    }
                    if (step >= last) {
                        return Weapon.get(next[step], seen.arm());
                    }
                    // It doesn't stop at once.
                    Vector3f blade = Weapon.get(poses[step], seen.weapon());
                    return step == 1 && last > 3 ? Forearm.held(after, blade) : null;
                });
    }

    /** The way through all steps that is least bad, turning included. */
    private static Vector3f[] best(Moment[] all, Vector3f[] pins, Vector3f first) {
        int size = SIDES * TILTS;
        int[][] came = new int[all.length][size];
        Vector3f[][] ways = new Vector3f[all.length][];
        double[] sum = new double[size];
        Vector3f side = first;
        for (int i = 0; i < all.length; i++) {
            // Carried along with the blade without turning about it.
            side = Weapon.square(side, all[i].blade);
            ways[i] = directions(side, all[i].blade);
            double[] bad = new double[size];
            for (int k = 0; k < size; k++) {
                bad[k] =
                        pins[i] == null
                                ? all[i].bad.of(ways[i][k])
                                : 1000 * (1 - ways[i][k].dot(pins[i]));
            }
            if (i > 0) {
                double turned = Math.toDegrees(all[i].blade.angle(all[i - 1].blade)) / STEP;
                double free = Math.toDegrees(1) / STEP / (TURNS + ALONG * turned);
                sum = step(sum, ways[i - 1], ways[i], free * free * STEP, came[i]);
            }
            for (int k = 0; k < size; k++) {
                sum[k] += bad[k] * STEP;
            }
        }
        int k = 0;
        for (int m = 1; m < size; m++) {
            k = sum[m] < sum[k] ? m : k;
        }
        Vector3f[] arms = new Vector3f[all.length];
        for (int i = all.length - 1; i >= 0; i--) {
            arms[i] = pins[i] == null ? ways[i][k] : pins[i];
            k = came[i][k];
        }
        return arms;
    }

    private static Vector3f[] directions(Vector3f side, Vector3f blade) {
        Vector3f[] all = new Vector3f[SIDES * TILTS];
        for (int k = 0; k < SIDES; k++) {
            Vector3f one = Around.turned(side, blade, 2 * Math.PI * k / SIDES);
            for (int n = 0; n < TILTS; n++) {
                double tilt = Forearm.TILTS * (2.0 * n / (TILTS - 1) - 1);
                all[k * TILTS + n] = Forearm.along(one, blade, tilt);
            }
        }
        return all;
    }

    private static double[] step(
            double[] sum, Vector3f[] before, Vector3f[] now, double much, int[] came) {
        double[] next = new double[sum.length];
        for (int k = 0; k < next.length; k++) {
            Vector3f arm = now[k];
            double least = Double.POSITIVE_INFINITY;
            for (int by = -FAR; by <= FAR; by++) {
                int side = Math.floorMod(k / TILTS + by, SIDES) * TILTS;
                for (int m = side; m < side + TILTS; m++) {
                    double here = sum[m] + much * arm.distanceSquared(before[m]);
                    if (here < least) {
                        least = here;
                        came[k] = m;
                    }
                }
            }
            next[k] = least;
        }
        return next;
    }

    /** Moves every step a little toward where it is less bad, which smoothing doesn't care for. */
    private void better(Moment[] all, Vector3f[] pins) {
        for (int i = 0; i < arms.length; i++) {
            if (pins[i] != null) {
                continue;
            }
            Vector3f blade = all[i].blade;
            Vector3f arm = arms[i];
            Vector3f one = Weapon.square(blade, arm);
            Vector3f two = new Vector3f(one).cross(arm);
            Vector3f to = new Vector3f();
            for (Vector3f way : List.of(one, two)) {
                Vector3f there = new Vector3f(arm).fma(LITTLE, way).normalize();
                Vector3f back = new Vector3f(arm).fma(-LITTLE, way).normalize();
                double worse = all[i].bad.of(there) - all[i].bad.of(back);
                to.fma((float) -worse / (2 * LITTLE) * GIVES, way);
            }
            float far = to.length();
            if (far > MOST) {
                to.mul(MOST / far);
            }
            arms[i] = Forearm.held(new Vector3f(arm).add(to).normalize(), blade);
        }
    }

    /** Takes out the corners, and closes the fist again where that opened it. */
    private void smooth(Moment[] all, Vector3f[] pins, double wide) {
        int far = (int) Math.ceil(3 * wide);
        Vector3f[] raw = arms.clone();
        for (int i = 0; i < arms.length; i++) {
            if (pins[i] != null) {
                continue;
            }
            Vector3f mean = new Vector3f();
            for (int by = -far; by <= far; by++) {
                int k = Math.clamp(i + by, 0, arms.length - 1);
                mean.fma((float) Math.exp(-by * by / (2 * wide * wide)), raw[k]);
            }
            arms[i] =
                    mean.lengthSquared() < 1.0E-6F
                            ? raw[i]
                            : Forearm.held(mean.normalize(), all[i].blade);
        }
    }

    /** Where the arm points, nearly: the blade may have moved on since the last step. */
    Vector3f at(double time) {
        double at = Math.clamp((time - from) / STEP, 0.0, arms.length - 1.0);
        int i = Math.min((int) at, arms.length - 2);
        float u = (float) (at - i);
        Vector3f a = arms[i];
        Vector3f b = arms[i + 1];
        // The speed at each step is that between its neighbors.
        Vector3f p = arms[Math.max(i - 1, 0)];
        Vector3f q = arms[Math.min(i + 2, arms.length - 1)];
        float v = 1 - u;
        return new Vector3f(a)
                .mul(v * v * (1 + 2 * u))
                .fma(u * u * (1 + 2 * v), b)
                .fma(u * v * v / 2, new Vector3f(b).sub(p))
                .fma(-u * u * v / 2, new Vector3f(q).sub(a))
                .normalize();
    }
}
