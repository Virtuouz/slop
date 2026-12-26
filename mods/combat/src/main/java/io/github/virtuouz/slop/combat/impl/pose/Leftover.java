package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What a movement that was broken off leaves behind: how far the body was from where the new one
 * wants it, and how much faster it moved. Both fade, so that the old movement runs out inside the
 * new one. A weapon turns as a whole, by the shortest way.
 */
final class Leftover {
    // How much further a speed alone may carry something before it comes back: a turn in degrees,
    // a place in one's own view in blocks and one of the model's in pixels, and a blade in radians.
    // What was faster comes back sooner.
    private static final double TURN = 25;
    private static final double VIEW = 0.3;
    private static final double PLACE = 5;
    private static final double BLADE = 1;

    private final double now;
    private final double ticks;
    private final Fading[] numbers = new Fading[Channel.SIZE];
    private final Fading[][] turns = new Fading[Weapon.ALL.size()][3];
    private final Bent[] arms = new Bent[Weapon.ALL.size()];
    // Of the body's arms that hold something, whose hands go where the arms bring them.
    private final Map<BodyArm, Bent> bents = new HashMap<>();

    /**
     * Something, and something else that is at an angle to it. Turned each by itself, they could
     * pass through each other.
     *
     * @param turn of the first, and of the side that the second is on
     * @param bend the angle between them
     */
    private record Bent(Fading[] turn, Fading bend) {}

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
     */
    Leftover(double[][] was, double[][] is, double little, double now, double ticks) {
        this.now = now;
        this.ticks = ticks;
        for (Channel channel : Channel.values()) {
            double far =
                    switch (channel) {
                        case TURN, LEAN -> TURN;
                        case VIEW_HAND, VIEW_OTHER, HOLD, AIM -> VIEW;
                        default -> PLACE;
                    };
            for (int i = channel.at(); i < channel.at() + channel.size(); i++) {
                double[] off = new double[3];
                for (int k = 0; k < 3; k++) {
                    off[k] = was[k][i] - is[k][i];
                }
                numbers[i] = Fading.of(off, little, ticks, far);
            }
        }
        for (int i = 0; i < turns.length; i++) {
            Weapon weapon = Weapon.ALL.get(i);
            turns[i] = turn(pose -> frame(weapon.blade(pose), weapon.edge(pose)), was, is, little);
            arms[i] = bent(weapon::blade, pose -> arm(weapon, pose), was, is, little);
        }
        List<BodyArm> known = BodyArm.placed(was[0]);
        for (BodyArm arm : BodyArm.placed(is[0])) {
            if (known.contains(arm)) {
                bents.put(
                        arm,
                        bent(
                                pose -> Weapon.get(pose, arm.arm()),
                                pose -> upper(arm, pose),
                                was,
                                is,
                                little));
                // Breathing and the like hold a hand a little off from there.
                for (int n = 0; n < 3; n++) {
                    double[] off = new double[3];
                    for (int k = 0; k < 3; k++) {
                        off[k] = beside(arm, was[k])[n] - beside(arm, is[k])[n];
                    }
                    numbers[arm.hand().at() + n] = Fading.of(off, little, ticks, PLACE);
                }
            }
        }
    }

    /** How far a hand is from where its arm brings it. */
    private static double[] beside(BodyArm arm, double[] pose) {
        double[] placed = pose.clone();
        Vector3f lower = Weapon.get(pose, arm.arm());
        arm.place(placed, Forearm.unfold(arm.drawn(pose, lower), lower), lower);
        int at = arm.hand().at();
        return new double[] {
            pose[at] - placed[at], pose[at + 1] - placed[at + 1], pose[at + 2] - placed[at + 2]
        };
    }

    private static Vector3f upper(BodyArm arm, double[] pose) {
        Vector3f lower = Weapon.get(pose, arm.arm());
        return Forearm.unfold(arm.drawn(pose, lower), lower);
    }

    private Bent bent(
            Function<double[], Vector3f> first,
            Function<double[], Vector3f> second,
            double[][] was,
            double[][] is,
            double little) {
        double[] off = new double[3];
        for (int k = 0; k < 3; k++) {
            off[k] = first.apply(was[k]).angle(second.apply(was[k]));
            off[k] -= first.apply(is[k]).angle(second.apply(is[k]));
        }
        return new Bent(
                turn(pose -> frame(first.apply(pose), second.apply(pose)), was, is, little),
                Fading.of(off, little, ticks, BLADE));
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

    private static Vector3f arm(Weapon weapon, double[] pose) {
        return Weapon.get(pose, weapon.arm());
    }

    double until() {
        return now + ticks;
    }

    void add(double[] pose, double at) {
        double t = at - now;
        if (t >= ticks) {
            return;
        }
        Vector3f[] blades = new Vector3f[turns.length];
        Vector3f[] edges = new Vector3f[turns.length];
        Vector3f[] forearms = new Vector3f[turns.length];
        double[] tilts = new double[turns.length];
        for (int i = 0; i < turns.length; i++) {
            blades[i] = Weapon.ALL.get(i).blade(pose);
            edges[i] = Weapon.ALL.get(i).edge(pose);
            forearms[i] = arm(Weapon.ALL.get(i), pose);
            tilts[i] = blades[i].angle(forearms[i]) + arms[i].bend.at(t);
            forearms[i] = Weapon.square(forearms[i], blades[i]);
            turn(arms[i].turn, t, forearms[i]);
        }
        Map<BodyArm, Runnable> after = new HashMap<>();
        bents.forEach(
                (arm, bent) -> {
                    Vector3f lower = Weapon.get(pose, arm.arm());
                    Vector3f side = Weapon.square(arm.drawn(pose, lower), lower);
                    double bend = upper(arm, pose).angle(lower) + bent.bend.at(t);
                    double[] beside = beside(arm, pose);
                    turn(bent.turn, t, side);
                    after.put(arm, () -> place(arm, pose, side, bend, beside, t));
                });
        for (int i = 0; i < pose.length; i++) {
            pose[i] += numbers[i].at(t);
        }
        for (int i = 0; i < turns.length; i++) {
            turn(turns[i], t, blades[i], edges[i]);
            Weapon.ALL.get(i).write(pose, blades[i], edges[i]);
            Vector3f arm = at(blades[i], forearms[i], tilts[i]);
            Weapon.put(pose, Weapon.ALL.get(i).arm(), arm);
        }
        after.values().forEach(Runnable::run);
    }

    private void place(
            BodyArm arm, double[] pose, Vector3f side, double bend, double[] beside, double t) {
        Vector3f blade = Weapon.get(pose, arm.weapon());
        Vector3f lower = Forearm.held(Weapon.get(pose, arm.arm()), blade);
        Weapon.put(pose, arm.arm(), lower);
        arm.place(pose, Forearm.unfold(at(lower, side, bend), lower), lower);
        for (int n = 0; n < 3; n++) {
            int at = arm.hand().at() + n;
            pose[at] += beside[n] + numbers[at].at(t);
        }
    }

    /**
     * A direction at an angle from another one.
     *
     * @param side to which side
     */
    private static Vector3f at(Vector3f from, Vector3f side, double angle) {
        return Weapon.square(side, from)
                .mul((float) Math.sin(angle))
                .fma((float) Math.cos(angle), from);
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
    private static Quaternionf frame(Vector3f along, Vector3f side) {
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
    static double place(double u) {
        return 1 - u * u * u * (10 - 15 * u + 6 * u * u);
    }

    /** How far a speed has carried it by then. */
    static double pace(double u) {
        return u - u * u * u * (6 - 8 * u + 3 * u * u);
    }
}
