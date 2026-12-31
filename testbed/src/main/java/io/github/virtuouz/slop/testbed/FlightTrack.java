package io.github.virtuouz.slop.testbed;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Absolute stage positions relative to the mark. Time in source frames, angles unwrapped. */
record FlightTrack(
        double fps,
        double[][] root,
        double[][] pose,
        double[][] spin,
        double[][] cast,
        double[][] lens,
        List<Follower> followers) {
    record Follower(
            double side,
            double height,
            double forward,
            double size,
            double spring,
            double damping,
            double phase) {}

    record Actor(
            Vec3 feet,
            Quaternionf turn,
            double yaw,
            double knee,
            double otherKnee,
            double reach,
            double open,
            double guard) {
        Vec3 point(double x, double y, double z) {
            return feet.add(0, .75, 0).add(rotate(turn, x, y, z));
        }

        Quaternionf arm(boolean right) {
            return new Quaternionf(turn)
                    .rotateZ(rad(right ? open : -guard * .35))
                    .rotateX(rad(right ? reach : guard));
        }

        Vec3 hand() {
            return point(-.3125, .625, 0).add(rotate(arm(true), 0, -.58, 0));
        }
    }

    record Weapon(Vec3 grip, Quaternionf turn) {
        static final int PIECES = 10;

        Vec3 point(double x, double y, double z) {
            return grip.add(rotate(turn, x, y, z));
        }

        Vec3 edge(int i) {
            double u = (double) i / PIECES;
            return point(1.57 + .33 * Math.sin(Math.PI * u) - .52 * u * u, 1.43 * u, 0);
        }

        boolean cuts(AABB box) {
            AABB hit = box.inflate(.09);
            Vec3 a = edge(0);
            if (hit.contains(a)) return true;
            for (int i = 1; i <= PIECES; i++) {
                Vec3 b = edge(i);
                if (hit.clip(a, b).isPresent()) return true;
                a = b;
            }
            return false;
        }
    }

    static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    static Vec3 rotate(Quaternionf q, double x, double y, double z) {
        var v = q.transform((float) x, (float) y, (float) z, new org.joml.Vector3f());
        return new Vec3(v.x, v.y, v.z);
    }

    double end() {
        return root[root.length - 1][0];
    }

    Vec3 position(double f) {
        double[] p = sample(root, f);
        return new Vec3(p[0], p[1] + p[4] * Math.sin(f * .21), p[2]);
    }

    Actor actor(double f) {
        double yaw = sample(root, f)[3];
        double[] a = sample(pose, f);
        Vec3 v = position(f + .5).subtract(position(f - .5)).yRot(rad(-yaw));
        double pitch = a[0] + Math.toDegrees(Math.atan2(v.z - .45 * v.y, .85));
        double bank = a[1] - Math.toDegrees(Math.atan2(v.x, 1.35));
        Quaternionf turn = new Quaternionf().rotationYXZ(rad(yaw), rad(pitch), rad(bank));
        return new Actor(position(f), turn, yaw, a[2], a[3], a[4], a[5], a[6]);
    }

    boolean released(double f) {
        return f >= cast[0][0] && f <= cast[cast.length - 1][0];
    }

    Weapon weapon(double f) {
        Vec3 grip;
        if (released(f)) {
            double[] p = sample(cast, f);
            grip = new Vec3(p[0], p[1], p[2]);
            // Blend the two ends back to the moving socket, including during a turn.
            if (p[3] < 1) grip = actor(f).hand().lerp(grip, p[3]);
        } else {
            grip = actor(f).hand();
        }
        double[] w = sample(spin, f);
        return new Weapon(
                grip,
                new Quaternionf().rotationXYZ(rad(w[2]), rad(w[1]), rad(w[0])).rotateX(rad(w[3])));
    }

    /** Bake at half frames so render order and skipped pictures cannot change the springs. */
    Vec3[] bake(Follower follower) {
        Vec3[] points = new Vec3[(int) Math.ceil(end() * 2) + 1];
        Vec3 speed = Vec3.ZERO;
        for (int i = 0; i < points.length; i++) {
            double f = i * .5;
            Actor actor = actor(f);
            Vec3 target =
                    actor.feet.add(
                            new Vec3(
                                            follower.side,
                                            follower.height
                                                    + .19 * Math.sin(f * .17 + follower.phase),
                                            follower.forward)
                                    .yRot(rad(actor.yaw)));
            Vec3 last = i == 0 ? target : points[i - 1];
            speed = speed.scale(follower.damping).add(target.subtract(last).scale(follower.spring));
            points[i] = last.add(speed);
        }
        return points;
    }

    /** Shape-preserving cubic. A flat interval stays flat and a reversal stops at its key. */
    static double[] sample(double[][] keys, double f) {
        int i = 0;
        while (i + 2 < keys.length && f > keys[i + 1][0]) i++;
        double[] a = keys[i], b = keys[i + 1];
        double dt = b[0] - a[0];
        double u = Math.clamp((f - a[0]) / dt, 0, 1);
        double[] result = new double[a.length - 1];
        for (int j = 1; j < a.length; j++) {
            double slope = (b[j] - a[j]) / dt;
            double left = i == 0 ? slope : tangent(keys[i - 1], a, j, slope);
            double right = i + 2 == keys.length ? slope : tangent(b, keys[i + 2], j, slope);
            result[j - 1] =
                    a[j]
                            + (b[j] - a[j]) * u * u * (3 - 2 * u)
                            + dt * u * (1 - u) * ((1 - u) * left - u * right);
        }
        return result;
    }

    private static double tangent(double[] a, double[] b, int j, double slope) {
        double other = (b[j] - a[j]) / (b[0] - a[0]);
        return slope * other <= 0 ? 0 : 2 * slope * other / (slope + other);
    }
}
