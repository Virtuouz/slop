package io.github.virtuouz.slop.bosses.beam;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A beam is everything within its radius of a line segment. Distances to that segment. */
public final class BeamMath {
    private BeamMath() {}

    public static double toPoint(Vec3 from, Vec3 to, double x, double y, double z) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double length = dx * dx + dy * dy + dz * dz;
        double t =
                length == 0
                        ? 0
                        : clamp(
                                ((x - from.x) * dx + (y - from.y) * dy + (z - from.z) * dz)
                                        / length);
        double ox = from.x + dx * t - x;
        double oy = from.y + dy * t - y;
        double oz = from.z + dz * t - z;
        return Math.sqrt(ox * ox + oy * oy + oz * oz);
    }

    /** From the segment to an upright line, as through a body standing at x and z. */
    public static double toUpright(
            Vec3 from, Vec3 to, double x, double bottom, double top, double z) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double rx = from.x - x;
        double ry = from.y - bottom;
        double rz = from.z - z;
        double a = dx * dx + dy * dy + dz * dz;
        double height = top - bottom;
        double e = height * height;
        double f = height * ry;
        double s;
        double t;
        if (a <= 1e-9) {
            s = 0;
            t = e <= 1e-9 ? 0 : clamp(f / e);
        } else {
            double c = dx * rx + dy * ry + dz * rz;
            if (e <= 1e-9) {
                t = 0;
                s = clamp(-c / a);
            } else {
                double b = dy * height;
                double under = a * e - b * b;
                s = under > 1e-9 ? clamp((b * f - c * e) / under) : 0;
                t = (b * s + f) / e;
                if (t < 0) {
                    t = 0;
                    s = clamp(-c / a);
                } else if (t > 1) {
                    t = 1;
                    s = clamp((b - c) / a);
                }
            }
        }
        double ox = rx + dx * s;
        double oy = ry + dy * s - height * t;
        double oz = rz + dz * s;
        return Math.sqrt(ox * ox + oy * oy + oz * oz);
    }

    /** From the segment to the nearest point of a box. */
    public static double toBox(Vec3 from, Vec3 to, AABB box) {
        // The distance from a point moving along the segment to a box only falls and then rises.
        double low = 0;
        double high = 1;
        for (int i = 0; i < 40; i++) {
            double a = low + (high - low) / 3;
            double b = high - (high - low) / 3;
            if (boxAt(from, to, a, box) <= boxAt(from, to, b, box)) {
                high = b;
            } else {
                low = a;
            }
        }
        return Math.sqrt(boxAt(from, to, (low + high) / 2, box));
    }

    private static double boxAt(Vec3 from, Vec3 to, double t, AABB box) {
        return box.distanceToSqr(from.lerp(to, t));
    }

    private static double clamp(double share) {
        return share < 0 ? 0 : share > 1 ? 1 : share;
    }
}
