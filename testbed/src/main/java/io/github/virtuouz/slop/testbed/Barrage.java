package io.github.virtuouz.slop.testbed;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Two independent followers on the 30 fps scene clock. Coordinates relative to the floor mark. */
final class Barrage {
    record Jaw(Vec3 pivot, Vec3 target, double hinge) {
        Vec3 muzzle() {
            return pivot.add(target.subtract(pivot).normalize().scale(.46));
        }
    }

    record Shot(int side, double release, double hit, Vec3 from, Vec3 to) {
        Vec3 position(double frame) {
            return from.lerp(to, Math.clamp((frame - release) / (hit - release), 0, 1));
        }
    }

    static final List<Shot> STREAM = stream();

    private Barrage() {}

    static double ease(double f, double start, double end) {
        double t = Math.clamp((f - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double step(double f) {
        // Constant lateral speed between the push and the check.
        double t = Math.clamp(f - 1118, 0, 65);
        return -.068 * (t < 6 ? t * t / 12 : t > 59 ? 59 - (65 - t) * (65 - t) / 12 : t - 3);
    }

    static Vec3 follow(double f, int side) {
        return new Vec3(side * 1.5, (f < 1000 ? 1.75 : 4.6) + .1 * Math.sin(f * .22 + side), -7);
    }

    /** Only position blends with spring lag. The hinge and line of fire sample this frame. */
    static Jaw jaw(double f, int side, Vec3 spring) {
        if (f < 1000) {
            double close = ease(f, 860, 876);
            double split = ease(f, 882, 898);
            Vec3 crown = new Vec3(-.1 + side * 1.7 * split, 2.94 - .85 * split, -7 + .12 * side);
            return new Jaw(
                    spring.lerp(crown, close * (1 - split)),
                    new Vec3(0, 1, 2),
                    6 + ease(f, 864 + side, 876) * 32 - 24 * split);
        }
        double rise = ease(f, 1080 + side * 4, 1097 + side * 4);
        double settle = ease(f, 1102, 1117);
        double loose = ease(f, 1171, 1183);
        Vec3 perch =
                new Vec3(
                        side * (2.25 - .6 * settle + loose),
                        4.55 - .47 * side + .38 * (1 - settle),
                        -6.6);
        Vec3 pivot = spring.lerp(perch, rise).add(-1.2 * loose, -.8 * loose, 1.3 * loose);
        double launch = 1116 + (side < 0 ? 2.5 : 0);
        double pulse = .5 + .5 * Math.cos((f - launch) * Math.PI * .4);
        double open = rise * (1 - loose);
        Vec3 target = new Vec3(step(f + 14) + 2.33 + .24 * side, .19, 1.57 + .19 * side);
        return new Jaw(
                pivot, target.add(0, 11 * rise * (1 - settle), 0), 7 + open * (31 + 8 * pulse));
    }

    private static List<Shot> stream() {
        List<Shot> shots = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            double f = 1116 + 2.5 * i;
            Jaw jaw = jaw(f, side, follow(f, side));
            shots.add(new Shot(side, f, f + 14, jaw.muzzle(), jaw.target()));
        }
        return List.copyOf(shots);
    }
}
