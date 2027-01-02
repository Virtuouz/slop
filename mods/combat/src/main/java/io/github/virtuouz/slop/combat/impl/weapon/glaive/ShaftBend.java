package io.github.virtuouz.slop.combat.impl.weapon.glaive;

import net.minecraft.world.phys.Vec3;

/** Model-space stations from the butt up the shaft, with a rigid continuation through the blade. */
public final class ShaftBend {
    public static final int SEGMENTS = 8;

    private ShaftBend() {}

    /** Local time on the displayed clip. Prediction can precede frame zero. */
    public static double picture(String node, double phase) {
        if (Glaive.loading(node)) return amount(phase - 2);
        if (!node.startsWith("spring_") && !node.startsWith("rush_")) return 0;
        int level = Integer.parseInt(node.substring(node.indexOf('_') + 1));
        return Math.max(level / 15., .13) * (1 - Math.clamp(phase / 2.5, 0, 1));
    }

    public static double amount(double age) {
        if (age < 0) return 0;
        if (age >= 15) return 1 - .005 * (1 - Math.cos((age - 15) * Math.PI));
        return age / 15;
    }

    public static Vec3[] stations(Vec3 butt, Vec3 axis, Vec3 away, double length, double amount) {
        var points = new Vec3[SEGMENTS + 1];
        var direction = axis.normalize();
        var bow = away.subtract(direction.scale(away.dot(direction))).normalize();
        if (bow.lengthSqr() < .5 || direction.lengthSqr() < .5 || !(length > 0)) {
            throw new IllegalArgumentException("A bend needs a plane and a positive free length");
        }
        points[0] = butt;
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = (3.5 - i) * .21 * Math.clamp(amount, 0, 1);
            var tangent = direction.scale(Math.cos(angle)).add(bow.scale(Math.sin(angle)));
            points[i + 1] = points[i].add(tangent.scale(length / SEGMENTS));
        }
        return points;
    }

    public static Vec3 along(Vec3[] points, double distance) {
        double section = points[1].distanceTo(points[0]);
        int i = Math.clamp((int) (distance / section), 0, SEGMENTS - 1);
        return points[i].lerp(points[i + 1], distance / section - i);
    }
}
