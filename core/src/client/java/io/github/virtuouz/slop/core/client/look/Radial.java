package io.github.virtuouz.slop.core.client.look;

import net.minecraft.world.phys.Vec3;

/** Tapered arcs in a plane normal to an arbitrary axis. Angles in radians. */
public record Radial(Vec3 center, Vec3 side, Vec3 up) {
    public static Radial around(Vec3 center, Vec3 axis) {
        Vec3 side =
                axis.cross(Math.abs(axis.y) > .98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                        .normalize();
        return new Radial(center, side, side.cross(axis).normalize());
    }

    public Vec3 point(double angle, double radius) {
        return center.add(side.scale(Math.cos(angle) * radius))
                .add(up.scale(Math.sin(angle) * radius));
    }

    public void whirl(
            Facets brush,
            int arms,
            double angle,
            double sweep,
            double inner,
            double outer,
            double width,
            int color) {
        for (int i = 0; i < arms; i++) {
            double start = angle + i * 2 * Math.PI / arms;
            Vec3 last = point(start, inner);
            for (int j = 1; j <= 10; j++) {
                double t = j * .1;
                Vec3 next = point(start + t * sweep, inner + (outer - inner) * t);
                brush.shaft(last, next, width * (1.1 - t), width * (1 - t), color);
                last = next;
            }
        }
    }
}
