package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.world.phys.Vec3;

/** A body drawn through cross-sections, each with its own size and strength. */
final class Loft {
    private Loft() {}

    /**
     * A section in the plane of a frame's run.
     *
     * @param high half its height, square to the way the body takes there
     * @param wide half its width
     * @param seen its strength from 0 to 1
     */
    record Ring(double x, double y, double high, double wide, double seen) {
        /** The same turned about a place in that plane. */
        Ring turned(double aboutX, double aboutY, double angle) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double dx = x - aboutX;
            double dy = y - aboutY;
            return new Ring(
                    aboutX + dx * cos - dy * sin,
                    aboutY + dx * sin + dy * cos,
                    high,
                    wide,
                    seen);
        }
    }

    /**
     * @param out to the right of the frame
     * @param color its alpha is replaced by the strength of each section, times {@code seen}
     */
    static void draw(
            Paint.Brush brush, Boxes.Frame frame, double out, int color, double seen, Ring... rings) {
        Vec3[][] corners = new Vec3[rings.length][];
        for (int i = 0; i < rings.length; i++) {
            corners[i] = corners(frame, out, rings, i);
        }
        for (int i = 0; i + 1 < rings.length; i++) {
            int first = Paint.alpha(color, seen * rings[i].seen);
            int second = Paint.alpha(color, seen * rings[i + 1].seen);
            for (int side = 0; side < 4; side++) {
                int next = (side + 1) % 4;
                brush.face(
                        corners[i][side],
                        corners[i][next],
                        corners[i + 1][next],
                        corners[i + 1][side],
                        0,
                        (double) i / (rings.length - 1),
                        1,
                        (i + 1.0) / (rings.length - 1),
                        first,
                        second);
            }
        }
        for (int end : new int[] {0, rings.length - 1}) {
            int shade = Paint.alpha(color, seen * rings[end].seen);
            Vec3[] c = corners[end];
            brush.face(c[0], c[1], c[2], c[3], 0, 0, 1, 1, shade, shade);
        }
    }

    private static Vec3[] corners(Boxes.Frame frame, double out, Ring[] rings, int i) {
        Ring ring = rings[i];
        Ring before = rings[Math.max(0, i - 1)];
        Ring after = rings[Math.min(rings.length - 1, i + 1)];
        double wayX = after.x - before.x;
        double wayY = after.y - before.y;
        double length = Math.max(1.0E-6, Math.hypot(wayX, wayY));
        double x = -wayY / length * ring.high;
        double y = wayX / length * ring.high;
        return new Vec3[] {
            frame.at(ring.x + x, ring.y + y, out - ring.wide),
            frame.at(ring.x + x, ring.y + y, out + ring.wide),
            frame.at(ring.x - x, ring.y - y, out + ring.wide),
            frame.at(ring.x - x, ring.y - y, out - ring.wide)
        };
    }
}
