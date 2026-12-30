package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3d;

/**
 * How a body is carried over the ground: its steps, its jumps and its turning on the spot. A foot
 * that is down moves back exactly as fast as the body moves on, so it doesn't slide.
 */
public final class Gait {
    /** The model's pixels in a block. */
    public static final double PIXELS = 16 / 0.9375;

    // A foot turns with the body this far before it is set down anew, in degrees.
    private static final double TURN = 28;
    private static final double STEP_TICKS = 4;

    private boolean started;
    private double yaw;
    private Moment last = new Moment();
    private Moment now = new Moment();

    /** Everything that is drawn between two ticks. */
    private static final class Moment {
        // How far through its two steps it is, in whole pairs of steps.
        double phase;
        double moving;
        // Where to: the main hand's side and forward.
        double side;
        double forward = 1;
        // Blocks a tick.
        double speed;
        double air;
        double rise;
        double sneak;
        double sprint;
        double landing;
        final double[] turned = new double[2];
        final double[] stepping = new double[2];

        Moment copy() {
            Moment copy = new Moment();
            copy.phase = phase;
            copy.moving = moving;
            copy.side = side;
            copy.forward = forward;
            copy.speed = speed;
            copy.air = air;
            copy.rise = rise;
            copy.sneak = sneak;
            copy.sprint = sprint;
            copy.landing = landing;
            System.arraycopy(turned, 0, copy.turned, 0, 2);
            System.arraycopy(stepping, 0, copy.stepping, 0, 2);
            return copy;
        }
    }

    /**
     * What the steps add to a pose.
     *
     * @param front where a walking body's front foot is, to the main hand's side, up and forward
     * @param rear the same for the other
     * @param frontTurn how far the standing front foot lags behind the body's turning, in degrees
     * @param frontLift how far it is lifted as it is set down anew
     * @param moving how much of the walking shows, 0 to 1
     * @param swing from -1 to 1: the main hand is in front at 1 and the other at -1
     * @param speed blocks a tick
     * @param forward how much of the way is forward, -1 to 1
     * @param drop how far the hips come down for the length of the steps
     * @param bounce how far they go up and down
     * @param air 0 on the ground, 1 in the air
     * @param rise how fast it goes up, in blocks a tick
     * @param landing how much of a landing the knees still take, 0 to 1
     */
    public record Step(
            Vector3d front,
            Vector3d rear,
            double frontTurn,
            double rearTurn,
            double frontLift,
            double rearLift,
            double moving,
            double swing,
            double speed,
            double forward,
            double drop,
            double bounce,
            double air,
            double rise,
            double landing,
            double sneak,
            double sprint) {
        /**
         * The same with less of the walking.
         *
         * @param part how much of it is left, 0 to 1
         */
        public Step walking(double part) {
            return part >= 1
                    ? this
                    : new Step(
                            front,
                            rear,
                            frontTurn,
                            rearTurn,
                            frontLift,
                            rearLift,
                            moving * Math.max(0, part),
                            swing,
                            speed,
                            forward,
                            drop,
                            bounce,
                            air,
                            rise,
                            landing,
                            sneak,
                            sprint);
        }
    }

    /**
     * Once a tick.
     *
     * @param side how far the body moved to the main hand's side, in blocks
     * @param forward how far it moved forward
     * @param up how far it moved up
     * @param bodyYaw how the body is turned, in degrees toward the main hand's side
     */
    public void tick(
            double side,
            double forward,
            double up,
            double bodyYaw,
            boolean ground,
            boolean sneaking,
            boolean sprinting) {
        last = now;
        now = now.copy();
        double speed = Math.hypot(side, forward);
        now.moving = toward(now.moving, Math.min(1, speed / 0.05), 0.3);
        if (speed > 0.005) {
            now.side += (side / speed - now.side) * 0.5;
            now.forward += (forward / speed - now.forward) * 0.5;
            now.speed += (speed - now.speed) * (now.moving < 0.3 ? 1 : 0.5);
        }
        if (ground) {
            now.phase += speed * PIXELS / stride(now);
            if (last.air > 0.5) {
                now.landing = Math.clamp(-last.rise * 2.2, 0.0, 1.0);
            }
        }
        if (now.landing > 0 && now.landing <= last.landing) {
            now.landing = Math.max(0, now.landing - 0.17);
        }
        now.air = toward(now.air, ground ? 0 : 1, ground ? 0.5 : 0.25);
        now.rise = ground ? 0 : up;
        now.sneak = toward(now.sneak, sneaking ? 1 : 0, 0.25);
        now.sprint = toward(now.sprint, sprinting && now.moving > 0.5 ? 1 : 0, 0.2);
        turn(started ? Math.IEEEremainder(bodyYaw - yaw, 360) : 0);
        started = true;
        yaw = bodyYaw;
    }

    // Standing feet stay where they are as the body turns, until one after the other steps after
    // it.
    private void turn(double by) {
        for (int foot = 0; foot < 2; foot++) {
            if (now.moving > 0.2 || now.air > 0.2 || Math.abs(by) > 60) {
                now.turned[foot] = now.turned[foot] * 0.5;
                now.stepping[foot] = 0;
                continue;
            }
            now.turned[foot] -= by;
            boolean other = now.stepping[1 - foot] > 0;
            if (now.stepping[foot] == 0 && !other && Math.abs(now.turned[foot]) > TURN) {
                now.stepping[foot] = 1;
            }
            if (now.stepping[foot] > 0) {
                now.turned[foot] *= Math.max(0, 1 - 1 / (now.stepping[foot] * STEP_TICKS));
                now.stepping[foot] = Math.max(0, now.stepping[foot] - 1 / STEP_TICKS);
                if (now.stepping[foot] < 0.01) {
                    now.stepping[foot] = 0;
                }
            }
        }
    }

    // How far a pair of steps goes, in pixels: the faster, the longer, and short ones sideways.
    private static double stride(Moment m) {
        return Math.clamp(14 + 120 * m.speed, 16, 70) * (1 - 0.35 * Math.abs(m.side));
    }

    // The part of a step in which the foot is down.
    private static double down(double speed) {
        return Math.clamp(0.6 - 1.3 * speed, 0.28, 0.56);
    }

    /** Unwrapped pairs of steps. The ground clock stops while airborne. */
    public double phase(double partial) {
        return mix(last.phase, now.phase, partial);
    }

    public double amplitude(double partial) {
        return smooth(mix(last.moving, now.moving, partial));
    }

    /** What is drawn {@code partial} of the way from the last tick to this one. */
    public Step at(double partial) {
        Moment m = now.copy();
        m.phase = mix(last.phase, now.phase, partial);
        m.moving = mix(last.moving, now.moving, partial);
        m.side = mix(last.side, now.side, partial);
        m.forward = mix(last.forward, now.forward, partial);
        m.speed = mix(last.speed, now.speed, partial);
        double way = 2 * Math.PI * m.phase;
        double length = down(m.speed) * stride(m);
        return new Step(
                foot(m, 0),
                foot(m, 0.5),
                mix(last.turned[0], now.turned[0], partial),
                mix(last.turned[1], now.turned[1], partial),
                lift(mix(last.stepping[0], now.stepping[0], partial)),
                lift(mix(last.stepping[1], now.stepping[1], partial)),
                smooth(m.moving),
                Math.cos(way),
                m.speed,
                m.forward,
                12 - Math.sqrt(Math.max(36, 11.7 * 11.7 - length * length / 4)),
                0.5 * Math.cos(2 * way + 2.4),
                smooth(mix(last.air, now.air, partial)),
                mix(last.rise, now.rise, partial),
                mix(last.landing, now.landing, partial),
                smooth(mix(last.sneak, now.sneak, partial)),
                smooth(mix(last.sprint, now.sprint, partial)));
    }

    private static double lift(double stepping) {
        return 1.6 * Math.sin(Math.PI * Math.clamp(stepping, 0, 1));
    }

    /** Where a foot is, that comes down in front when {@code m.phase + ahead} is whole. */
    private static Vector3d foot(Moment m, double ahead) {
        double at = m.phase + ahead;
        at -= Math.floor(at);
        double down = down(m.speed);
        double length = down * stride(m);
        double along;
        double up = 0;
        if (at < down) {
            along = length * (0.5 - at / down);
        } else {
            // It leaves the ground and comes back to it as fast as the ground goes by.
            double u = (at - down) / (1 - down);
            double u2 = u * u;
            double u3 = u2 * u;
            double back = -length * (1 - down) / down;
            along = length * (3 * u2 - 2 * u3 - 0.5) + back * (u3 - 2 * u2 + u) + back * (u3 - u2);
            up = (2.2 + 15 * m.speed) * Math.sin(Math.PI * Math.pow(u, 0.8));
        }
        return new Vector3d(along * m.side, up, along * m.forward);
    }

    private static double toward(double from, double to, double step) {
        return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
    }

    private static double mix(double a, double b, double part) {
        return a + (b - a) * part;
    }

    private static double smooth(double p) {
        return p * p * (3 - 2 * p);
    }
}
