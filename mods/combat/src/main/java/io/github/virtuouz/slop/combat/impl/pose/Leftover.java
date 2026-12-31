package io.github.virtuouz.slop.combat.impl.pose;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What a movement that was broken off leaves behind: how far the body was from where the new one
 * wants it, and how much faster it moved. Both fade, so that the old movement runs out inside the
 * new one. A weapon turns as a whole, by the shortest way.
 */
public final class Leftover {
    // How much further a speed alone may carry something before it comes back: a turn in degrees,
    // a place in one's own view in blocks and one of the model's in pixels, and a blade in radians.
    // What was faster comes back sooner.
    private static final double TURN = 25;
    private static final double VIEW = 0.3;
    private static final double PLACE = 5;
    private static final double BLADE = 1;

    // The pose that is gone over to.
    private final double[] is;
    private final double now;
    private final double ticks;
    private final double armTicks;
    private final Fading[] numbers = new Fading[Channel.SIZE];
    private final Fading[][] turns = new Fading[Weapon.ALL.size()][3];
    // How each weapon goes around the arm that holds it, or null where it needn't.
    private final Past[] past = new Past[Weapon.ALL.size()];
    // The arms in one's own view, and how each gets from the old movement into the new one.
    private final List<SeenArm> seen;
    private final List<ArmWay> arms = new ArrayList<>();
    private final List<ArmWay> theirs = new ArrayList<>();

    /** One number that fades away from a place, a speed and a change of speed. */
    private record Fading(double off, double pace, double bend, double ticks, double soon) {
        /**
         * @param off how far off it is now and at the next two moments
         */
        static Fading of(double[] off, double little, double ticks, double far) {
            double pace = (4 * off[1] - 3 * off[0] - off[2]) / (2 * little);
            double bend = (off[0] - 2 * off[1] + off[2]) / (little * little);
            double soon = Math.min(ticks, far / (0.2 * Math.abs(pace) + 1.0E-9));
            double most = far / (0.02 * soon * soon + 1.0E-9);
            return new Fading(off[0], pace, Math.clamp(bend, -most, most), ticks, soon);
        }

        double at(double t) {
            double left = t < ticks ? off * place(t / ticks) : 0;
            if (t < soon) {
                double u = t / soon;
                double v = 1 - u;
                left += pace * soon * Leftover.pace(u) + bend * soon * soon * u * u * v * v * v / 2;
            }
            return left;
        }
    }

    /**
     * @param was the pose at the time of the change and at two moments after it, had there been
     *     none
     * @param is the new movement's at the same times
     * @param little how far apart these are
     * @param ticks how long it takes to fade
     * @param armTicks how long the arms in one's own view take, at least as long
     * @param next the new movement at any time, as far as it is known, or null if nobody sees the
     *     arms
     * @param over whether a weapon in one's own view that would cross its arm's line goes around
     *     that, over the arm
     */
    Leftover(
            double[][] was,
            double[][] is,
            double little,
            double now,
            double ticks,
            double armTicks,
            @Nullable DoubleFunction<double[]> next,
            boolean over) {
        this.is = is[0];
        this.now = now;
        this.ticks = ticks;
        this.armTicks = armTicks;
        for (Channel channel : Channel.values()) {
            double far =
                    switch (channel) {
                        case TURN, LEAN, SPIN, EMPTY_ARM -> TURN;
                        case VIEW_HAND, VIEW_OTHER, HOLD, AIM, WALK, DRAG -> VIEW;
                        default -> PLACE;
                    };
            for (int i = channel.at(); i < channel.at() + channel.size(); i++) {
                double[] off = new double[3];
                for (int k = 0; k < 3; k++) {
                    off[k] = was[k][i] - is[k][i];
                }
                if (channel == Channel.SPIN) {
                    // A whole turn is none.
                    double whole = 360 * Math.rint(off[0] / 360);
                    for (int k = 0; k < 3; k++) {
                        off[k] -= whole;
                    }
                }
                numbers[i] = Fading.of(off, little, ticks, far);
            }
        }
        for (int i = 0; i < turns.length; i++) {
            Weapon weapon = Weapon.ALL.get(i);
            turns[i] = turn(pose -> frame(weapon.blade(pose), weapon.edge(pose)), was, is, little);
        }
        seen = next == null ? List.of() : Forearm.arms(is[0]);
        if (next == null) {
            return;
        }
        if (over) {
            double[] halfway = next.apply(now + ticks / 2).clone();
            fade(halfway, ticks / 2);
            for (int i = 0; i < turns.length; i++) {
                past[i] = past(Weapon.ALL.get(i), was[0], is[0], halfway);
            }
        }
        // Straight from the one to the other an arm would whip around, if they are far apart: it
        // goes a way of its own.
        double[][] steps = new double[(int) Math.ceil(armTicks / ArmWay.STEP) + 2][];
        double[][] blended = new double[steps.length][];
        for (int i = 0; i < steps.length; i++) {
            steps[i] = next.apply(now + i * ArmWay.STEP);
            blended[i] = steps[i].clone();
            if (i * ArmWay.STEP < ticks) {
                fade(blended[i], i * ArmWay.STEP);
            }
        }
        for (SeenArm arm : seen) {
            theirs.add(ArmWay.along(steps, arm.arm()));
            arms.add(ArmWay.between(arm, was, little, blended, steps));
        }
    }

    /**
     * A weapon on its way past the arm that holds it, which no closed fist allows straight across.
     *
     * @param arm where that arm points meanwhile, more or less
     * @param by how far the weapon keeps away from there, halfway and in radians
     */
    private record Past(Vector3f arm, double by) {}

    @Nullable
    private static Past past(Weapon weapon, double[] was, double[] is, double[] halfway) {
        if (!weapon.blade().own()) {
            return null;
        }
        Channel holds = weapon.hand() > 0 ? Channel.VIEW_ARM : Channel.VIEW_OTHER_ARM;
        Vector3f arm = Weapon.get(was, holds).add(Weapon.get(is, holds)).normalize();
        double tilt = Math.PI / 2 - arm.angle(weapon.blade(halfway));
        double by = tilt - Math.toRadians(Forearm.tilts());
        return by > 0 ? new Past(arm, by) : null;
    }

    /** Whether a weapon in one's own view comes past the arm that holds it between two poses. */
    static boolean passes(double[] was, double[] is) {
        double[] halfway = was.clone();
        for (int i = 0; i < halfway.length; i++) {
            halfway[i] += is[i];
        }
        return Weapon.ALL.stream().anyMatch(weapon -> past(weapon, was, is, halfway) != null);
    }

    private Fading[] turn(
            Function<double[], Quaternionf> frame, double[][] was, double[][] is, double little) {
        Vector3f[] by = new Vector3f[3];
        for (int k = 0; k < 3; k++) {
            Quaternionf turn = frame.apply(was[k]).mul(frame.apply(is[k]).conjugate());
            by[k] = around(turn, k == 0 ? null : by[0]);
        }
        Fading[] fading = new Fading[3];
        for (int n = 0; n < 3; n++) {
            double[] off = {by[0].get(n), by[1].get(n), by[2].get(n)};
            fading[n] = Fading.of(off, little, ticks, BLADE);
        }
        return fading;
    }

    double until() {
        return now + ticks;
    }

    void add(double[] pose, double at) {
        double t = at - now;
        if (t >= armTicks) {
            return;
        }
        Vector3f[] to = new Vector3f[seen.size()];
        for (int i = 0; i < to.length; i++) {
            to[i] = Weapon.get(pose, seen.get(i).arm());
        }
        if (t < ticks) {
            fade(pose, t);
        }
        for (int i = 0; i < to.length; i++) {
            // The new movement may go on a little differently from how it looked then.
            SeenArm arm = seen.get(i);
            Vector3f forearm = arms.get(i).at(t).add(to[i]).sub(theirs.get(i).at(t)).normalize();
            Weapon.put(pose, arm.arm(), Forearm.held(forearm, Weapon.get(pose, arm.weapon())));
        }
    }

    /** All but the arms in one's own view. */
    private void fade(double[] pose, double t) {
        Vector3f[] blades = new Vector3f[turns.length];
        Vector3f[] edges = new Vector3f[turns.length];
        for (int i = 0; i < turns.length; i++) {
            blades[i] = Weapon.ALL.get(i).blade(pose);
            edges[i] = Weapon.ALL.get(i).edge(pose);
        }
        for (int i = 0; i < pose.length; i++) {
            pose[i] += numbers[i].at(t);
        }
        Forearm.keepHold(pose, is);
        for (int i = 0; i < turns.length; i++) {
            turn(turns[i], t, blades[i], edges[i]);
            if (past[i] != null) {
                double u = t / ticks;
                double by = past[i].by * 16 * u * u * (1 - u) * (1 - u);
                Vector3f line = new Vector3f(past[i].arm).cross(blades[i]).normalize();
                blades[i].rotateAxis((float) by, line.x, line.y, line.z);
                edges[i].rotateAxis((float) by, line.x, line.y, line.z);
            }
            Weapon.ALL.get(i).write(pose, blades[i], edges[i]);
        }
    }

    private static void turn(Fading[] turn, double t, Vector3f... all) {
        Vector3f by =
                new Vector3f((float) turn[0].at(t), (float) turn[1].at(t), (float) turn[2].at(t));
        float angle = by.length();
        if (angle > 1.0E-6F) {
            by.div(angle);
            for (Vector3f one : all) {
                one.rotateAxis(angle, by.x, by.y, by.z);
            }
        }
    }

    /**
     * @param along what is to be turned
     * @param side anything beside it
     */
    static Quaternionf frame(Vector3f along, Vector3f side) {
        Vector3f across = Weapon.square(side, along);
        return new Quaternionf()
                .setFromNormalized(new Matrix3f(across, along, new Vector3f(across).cross(along)));
    }

    /**
     * A turn as the line it goes around, as long as its angle.
     *
     * @param near one that it is to be counted like, or null for the shortest
     */
    private static Vector3f around(Quaternionf turn, @Nullable Vector3f near) {
        if (turn.w < 0) {
            turn.mul(-1);
        }
        Vector3f line = new Vector3f(turn.x, turn.y, turn.z);
        double sine = line.length();
        if (sine < 1.0E-7) {
            return line.zero();
        }
        double angle = 2 * Math.atan2(sine, turn.w);
        line.div((float) sine);
        Vector3f around = new Vector3f(line).mul((float) angle);
        Vector3f other = new Vector3f(line).mul((float) (angle - 2 * Math.PI));
        return near != null && other.distance(near) < around.distance(near) ? other : around;
    }

    /** How much is left of a place at a part of the time. */
    public static double place(double u) {
        return 1 - u * u * u * (10 - 15 * u + 6 * u * u);
    }

    /** How far a speed has carried it by then. */
    public static double pace(double u) {
        return u - u * u * u * (6 - 8 * u + 3 * u * u);
    }
}
