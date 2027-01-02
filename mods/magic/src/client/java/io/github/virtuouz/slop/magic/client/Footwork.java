package io.github.virtuouz.slop.magic.client;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Tick-driven world-space ankle targets. Drawing never advances the planner. */
final class Footwork {
    static final double PIXEL = .05859375,
            THIGH = 6 * PIXEL,
            SHIN = 4.75 * PIXEL,
            ANKLE = 1.25 * PIXEL,
            SOCKET = 1.9 * PIXEL;

    interface Floor {
        double top(Vec3 at);
    }

    static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double wrap(double t) {
        return Math.atan2(Math.sin(t), Math.cos(t));
    }

    static void solve(Vec3[] p, int h, Vec3 sole, double angle) {
        var delta = sole.add(0, ANKLE, 0).subtract(p[h]);
        var axis = delta.lengthSqr() < 1e-10 ? new Vec3(0, -1, 0) : delta.normalize();
        double d = Math.clamp(delta.length(), THIGH - SHIN + .00001, THIGH + SHIN - .00001);
        var pole = new Vec3(Math.sin(angle), 0, Math.cos(angle));
        var bend = pole.subtract(axis.scale(axis.dot(pole))).normalize();
        double along = (THIGH * THIGH - SHIN * SHIN + d * d) / (2 * d);
        p[h + 1] =
                p[h].add(axis.scale(along))
                        .add(bend.scale(Math.sqrt(Math.max(0, THIGH * THIGH - along * along))));
        p[h + 2] = p[h].add(axis.scale(d));
        p[h + 3] = p[h + 2].add(0, -ANKLE, 0);
    }

    // Staff guard from #1184 Guard.STAFF. The right boot leads.
    private static final Vec3 FRONT = new Vec3(-.095, 0, .3265);
    private final Vec3[] from = new Vec3[2], to = new Vec3[2];
    private Vec3 previous, launch;
    private int swing;
    private double phase;
    private boolean sliding;
    private double yaw;
    boolean travelling;
    boolean running;
    String direction = "Forward";

    // Authored ground rolls carry both boots. No walking step can survive
    // the roll and pick up at the old world anchor on return to guard.
    void release() {
        previous = null;
        launch = null;
        sliding = false;
        running = false;
        travelling = false;
    }

    void tick(Vec3 root, double heading, boolean slide, Floor floor) {
        boolean reset = previous == null || root.distanceTo(previous) > 1.1;
        Vec3 delta = reset ? Vec3.ZERO : root.subtract(previous);
        previous = root;
        Vec3 motion = delta.multiply(1, 0, 1);
        double speed = motion.length();
        if (reset) {
            yaw = heading;
            phase = 0;
            for (int k = 0; k < 2; k++)
                from[k] = to[k] = root.add(FRONT.scale(1 - 2 * k).yRot((float) heading));
        }
        for (int k = 0; k < 2; k++) from[k] = to[k];
        // The final eased slice can be smaller than the movement threshold.
        // Never treat that one tick as a stop followed by a fresh departure.
        boolean coast = sliding && !reset && speed < .006;
        sliding = slide;
        if (!reset && (slide || coast)) {
            for (int k = 0; k < 2; k++) to[k] = to[k].add(delta);
            if (launch != null) launch = launch.add(delta);
            return;
        }
        yaw += wrap(heading - yaw) * .4;
        boolean moving = !reset && speed > .006;
        if (moving && !travelling && phase == 0) {
            // Release the trailing foot before the root can pull it out of reach.
            swing = motion.dot(FRONT.yRot((float) heading)) > 0 ? 1 : 0;
            phase = 0;
        }
        travelling = moving;
        running = moving && speed > .14;
        if (travelling) {
            Vec3 local = motion.yRot((float) -heading);
            direction =
                    new String[] {
                                "Forward",
                                "ForwardLeft",
                                "Left",
                                "BackLeft",
                                "Back",
                                "BackRight",
                                "Right",
                                "ForwardRight"
                            }
                            [
                            Math.floorMod(
                                    (int) Math.round(Math.atan2(local.x, local.z) * 4 / Math.PI),
                                    8)];
        }
        if (phase == 0) {
            if (!travelling) {
                for (int k = 0; k < 2; k++) {
                    if (to[k].distanceTo(root.add(FRONT.scale(1 - 2 * k).yRot((float) yaw)))
                            > .025) {
                        swing = k;
                        break;
                    }
                    if (k == 1) return;
                }
            }
            launch = to[swing];
        }
        // First lengthen the step, then raise cadence to at most three per second.
        phase = Math.min(1, phase + Math.clamp(speed / .9, .1, .15));
        Vec3 stance = FRONT.scale(1 - 2 * swing).yRot((float) yaw);
        Vec3 target =
                root.add(travelling ? lanes(stance, motion) : stance)
                        .add(motion.normalize().scale(Math.min(.30, 5 * speed)));
        Vec3 pad = launch.lerp(target, ease(phase));
        to[swing] =
                new Vec3(
                        pad.x,
                        floor.top(pad) + .082 * Math.pow(Math.sin(Math.PI * phase), 2),
                        pad.z);
        if (phase > .99999) {
            phase = 0;
            swing = 1 - swing;
        }
    }

    // Wider lanes when the boots pass. Keep the right leg forward on lateral steps.
    private Vec3 lanes(Vec3 stance, Vec3 motion) {
        var dir = motion.normalize();
        Vec3 side = stance.subtract(dir.scale(dir.dot(stance)));
        var lane = new Vec3(dir.z, 0, -dir.x);
        double separation = side.dot(lane);
        if (Math.abs(separation) < .15) {
            double sign = separation == 0 ? (swing == 0 ? -1 : 1) : Math.signum(separation);
            side = lane.scale(.15 * sign);
        }
        return side;
    }

    void draw(Vec3[] a, Quaternionf[] q, Vec3 root, float heading, float partial) {
        if (previous == null) return;
        var pads = new Vec3[2];
        double pelvis = Math.toRadians(56) + wrap(yaw - heading);
        double height = a[0].y;
        for (int k = 0; k < 2; k++) {
            pads[k] = from[k].lerp(to[k], partial).subtract(root).yRot(-heading);
            var socket = new Vec3((k * 2 - 1) * SOCKET, 0, 0).yRot((float) pelvis);
            height =
                    Math.min(
                            height,
                            pads[k].y
                                    + ANKLE
                                    + Math.sqrt(
                                            Math.max(
                                                    .12,
                                                    .629 * .629
                                                            - pads[k].subtract(socket)
                                                                    .horizontalDistanceSqr())));
        }
        a[0] = new Vec3(0, height, 0);
        for (int k = 0; k < 2; k++) {
            int j = 7 + 7 * k;
            double angle = wrap(yaw - heading) + (k == 0 ? 0 : Math.toRadians(71));
            q[k + 3] = new Quaternionf().rotationY((float) angle);
            a[j] = a[0].add(new Vec3((k * 2 - 1) * SOCKET, 0, 0).yRot((float) pelvis));
            // Open the knees slightly as the boots pass.
            double pass = 1 - ease((pads[0].distanceTo(pads[1]) - .30) / .4);
            solve(a, j, pads[k], pelvis + .84 * wrap(angle - pelvis) + (2 * k - 1) * .85 * pass);
        }

        // Splay a crossing knee about its hip-ankle axis. Both bone lengths
        // and the world plant remain unchanged.
        for (int j : new int[] {7, 14}) {
            Vec3 axis = a[j + 2].subtract(a[j]).normalize();
            Vec3 center = a[j].add(axis.scale(axis.dot(a[j + 1].subtract(a[j]))));
            Vec3 bend = a[j + 1].subtract(center);
            Vec3 outward = new Vec3(j == 7 ? -1 : 1, 0, 0).yRot((float) pelvis);
            Vec3 pole = outward.subtract(axis.scale(axis.dot(outward))).normalize();
            double tight = 1 - ease((a[8].distanceTo(a[15]) - .25) / .145);
            Vec3 adjusted = bend.normalize().lerp(pole, .76 * tight).normalize();
            a[j + 1] = center.add(adjusted.scale(bend.length()));
        }
    }
}
