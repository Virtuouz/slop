package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.world.phys.Vec3;

/** Boxes that stand in the world, for what comes off Bula. */
final class Boxes {
    private Boxes() {}

    /** Upright, turned to a direction. */
    static Frame upright(Vec3 at, Vec3 to) {
        Vec3 flat = to.multiply(1, 0, 1);
        Vec3 ahead = flat.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flat.normalize();
        return new Frame(at, ahead, new Vec3(0, 1, 0), new Vec3(-ahead.z, 0, ahead.x));
    }

    /** Turned to a direction that may go up or down. */
    static Frame along(Vec3 at, Vec3 to) {
        Vec3 ahead = to.normalize();
        if (Math.abs(ahead.y) > 0.99) {
            return new Frame(at, ahead, new Vec3(1, 0, 0), new Vec3(0, 0, 1));
        }
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x).normalize();
        return new Frame(at, ahead, right.cross(ahead), right);
    }

    /** A place in the world and which way is ahead, up and right there. */
    record Frame(Vec3 origin, Vec3 ahead, Vec3 up, Vec3 right) {
        Vec3 at(double x, double y, double z) {
            return origin.add(ahead.scale(x)).add(up.scale(y)).add(right.scale(z));
        }
    }

    /** A box turned about its middle in the plane of its run. */
    static void box(
            Paint.Brush brush,
            Frame frame,
            Vec3 middle,
            double long_,
            double high,
            double wide,
            double turn,
            int color) {
        Vec3[] p = new Vec3[8];
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        for (int i = 0; i < 8; i++) {
            double x = ((i & 1) == 0 ? -0.5 : 0.5) * long_;
            double y = ((i & 2) == 0 ? -0.5 : 0.5) * high;
            double z = ((i & 4) == 0 ? -0.5 : 0.5) * wide;
            p[i] =
                    frame.at(
                            middle.x + x * cos - y * sin,
                            middle.y + x * sin + y * cos,
                            middle.z + z);
        }
        int[][] faces = {
            {2, 3, 1, 0}, {6, 7, 5, 4}, {2, 3, 7, 6}, {0, 1, 5, 4}, {0, 2, 6, 4}, {1, 3, 7, 5}
        };
        for (int[] f : faces) {
            brush.face(p[f[0]], p[f[1]], p[f[2]], p[f[3]], 0, 0, 1, 1, color, color);
        }
    }
}
