package io.github.virtuouz.slop.core.client.fx;

import net.minecraft.world.phys.Vec3;

/** Continuous render-time paths. Time is in ticks including the frame fraction. */
public final class Motion {
    private Motion() {}

    public static double ease(double a, double b, double time) {
        double t = Math.clamp((time - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static double spring(double t) {
        double x = Math.clamp(t, 0, 1) - 1;
        return 1 + x * x * (2.4 * x + 1.4);
    }

    /** Distance at unit initial speed under exponential drag. */
    public static double travel(double age, double drag) {
        return drag == 0 ? age : -Math.expm1(-age * drag) / drag;
    }

    public static Vec3 fragment(
            Vec3 origin, Vec3 velocity, double age, double drag, double gravity) {
        return origin.add(velocity.scale(travel(age, drag))).add(0, -.5 * gravity * age * age, 0);
    }

    @FunctionalInterface
    public interface Stroke {
        void segment(Vec3 a, Vec3 b, double startWidth, double endWidth);
    }

    /** Blend successive paths at their control points. Endpoints stay attached. */
    public static void lightning(
            Vec3 a, Vec3 b, double age, double seed, double spread, double size, Stroke stroke) {
        Vec3 axis = b.subtract(a), side = axis.cross(new Vec3(0, 1, 0)).normalize();
        if (side.lengthSqr() == 0) side = new Vec3(1, 0, 0);
        Vec3 up = side.cross(axis).normalize();
        // Changing the number as the endpoints move would shift every branch at once.
        int n = 18;
        double clock = age * .24 + seed, path = Math.floor(clock), mix = ease(.42, 1, clock - path);
        Vec3 last = a;
        double previous = 0;
        for (int i = 1; i <= n; i++) {
            double u = (i + .22 * Math.sin(i * 2.8 + age * 1.6 + seed)) / n;
            double noise = i * 17.1 + seed * 13 + path * 4.9;
            double w = spread * Math.sin(Math.PI * u);
            double x = Math.sin(noise) * (1 - mix) + Math.sin(noise + 4.9) * mix;
            double y = Math.cos(noise * 1.47) * (1 - mix) + Math.cos((noise + 4.9) * 1.47) * mix;
            Vec3 p =
                    i == n
                            ? b
                            : a.lerp(b, u)
                                    .add(side.scale(w * (x + .28 * Math.sin(age * 1.8 + i))))
                                    .add(up.scale(w * (y + .23 * Math.cos(age * 2 - i))));
            double width = i == n ? 0 : size * (.68 + .32 * Math.sin(age * 2.1 - i + seed));
            stroke.segment(last, p, previous, width);
            if (i % 5 == 2 && i < n) {
                double flicker = ease(-.3, 1, Math.sin(seed + i + age * 1.55));
                if (flicker > 0)
                    stroke.segment(
                            p,
                            p.add(side.scale(w * x * 1.5)).add(axis.scale(.09 * flicker)),
                            width * .8 * flicker,
                            0);
            }
            previous = width;
            last = p;
        }
    }
}
