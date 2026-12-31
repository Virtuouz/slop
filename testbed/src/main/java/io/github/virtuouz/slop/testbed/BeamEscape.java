package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** S053–054. Absolute pictures at 30 Hz including both neighbouring marks. */
final class BeamEscape {
    private static final float PIXELS = 16 / .9375f;
    private static final float[] FLOOR = {.5f, 80, .5f};
    static final FigureClip RUNNER = runner();
    static final FigureClip KNIGHT = knight();
    private final Map<String, List<float[]>> tracks = new HashMap<>();

    private static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    private void key(String joint, int f, double x, double y, double z, Quaternionf q) {
        tracks.computeIfAbsent(joint, k -> new ArrayList<>())
                .add(new float[] {f, (float) x, (float) y, (float) z, q.x, q.y, q.z, q.w});
    }

    private void rotate(String joint, int f, Quaternionf q) {
        key(joint, f, 0, 0, 0, q);
    }

    // Hip position in blocks. Bank the whole figure, then twist through the waist.
    private void body(
            int f,
            double x,
            double y,
            double z,
            int bank,
            int yaw,
            int twist,
            int lean,
            int right,
            int kneeR,
            int left,
            int kneeL) {
        var roll = new Quaternionf().rotationZ(rad(bank));
        var pelvis = new Quaternionf(roll).rotateY(rad(yaw));
        key("hips", f, x * PIXELS, -y * PIXELS, -z * PIXELS, pelvis);
        rotate(
                "waist",
                f,
                new Quaternionf(pelvis).rotateY(rad(twist * .5)).rotateX(rad(lean * .5)));
        rotate("chest", f, new Quaternionf(pelvis).rotateY(rad(twist)).rotateX(rad(lean)));
        rotate("head", f, roll.rotateY(rad(yaw + twist * .6)).rotateX(rad(lean * .6)));
        rotate("leg_r", f, new Quaternionf(pelvis).rotateZ(rad(16)).rotateX(rad(right)));
        rotate("leg_l", f, new Quaternionf(pelvis).rotateZ(rad(-20)).rotateX(rad(left)));
        rotate("knee_r", f, new Quaternionf().rotationX(rad(kneeR)));
        rotate("knee_l", f, new Quaternionf().rotationX(rad(kneeL)));
    }

    // Aim from shoulder to grip in camera-facing model pixels. Zero points down,
    // positive sweeps to screen right. Pitch the tip away from the lens last.
    private void grip(int f, int side, int x, int y, int z, int sweep, int pitch) {
        String suffix = side < 0 ? "_r" : "_l";
        var arm =
                Limb.reach(
                        new Vector3f(),
                        new Vector3f(-x, -y, -z),
                        Skeleton.ARM,
                        4,
                        true,
                        new Vector3f(side, 1, 1),
                        side);
        rotate("arm" + suffix, f, arm.turn());
        rotate("elbow" + suffix, f, new Quaternionf().rotationX(arm.bend().angle()));
        rotate("blade" + suffix, f, new Quaternionf().rotationZ(rad(sweep)).rotateX(rad(-pitch)));
    }

    private void blades(
            int f, int x, int y, int z, int a, int b, int u, int v, int w, int c, int d) {
        grip(f, -1, x, y, z, a, b);
        grip(f, 1, u, v, w, c, d);
    }

    private static FigureClip runner() {
        var p = new BeamEscape();
        p.body(2013, -1, 0.67, -7.5, 0, -8, 11, 8, -16, 29, 6, 12);
        p.body(2015, -1, 0.63, -7.45, 0, -15, 26, 18, -30, 40, 8, 20);
        p.body(2017, -1.1, 0.46, -6.5, -8, -32, 61, 52, -68, 89, 26, 22);
        p.body(2020, -1.31, 0.51, -4, 8, 32, 42, 60, 21, 46, -72, 78);
        p.body(2023, -1.72, 0.39, -2, 10, 94, 58, 51, 16, 20, -86, 95);
        p.body(2026, -2.23, 0.41, -0.17, 8, 174, 52, 44, -84, 93, 21, 17);
        p.body(2030, -2.85, 0.38, 1.26, -11, 171, 40, 57, -91, 106, 22, 18);
        p.body(2032, -2.9, 0.4, 1.64, -12, 204, -28, 46, -85, 105, 18, 19);
        p.body(2035, -2.92, 0.48, 2.12, 8, 216, 47, 22, -63, 91, 19, 21);
        p.body(2045, -2.92, 0.47, 2.13, 7, 218, 43, 25, -66, 94, 18, 20);
        p.body(2050, -2.67, 0.64, 2, 0, 233, 4, 12, 10, 22, -46, 65);
        p.body(2054, -2.38, 0.49, 1.88, -8, 228, -52, 55, -75, 95, 19, 20);
        p.body(2056, -2.3, 0.39, 1.84, -11, 227, -58, 63, -91, 117, 28, 12);
        p.body(2057, -2.24, 0.77, 1.79, -6, 233, -13, 20, -19, 21, 15, 8);
        p.body(2059, -1.7, 2.38, 1.206, 7, 249, 31, -14, -69, 83, 18, 24);
        p.body(2061, -1.2, 3.48, 0.691, 11, 277, 8, 23, -103, 126, -27, 81);
        p.body(2063, -0.74, 4.06, 0.207, 19, 327, -18, 47, -115, 134, -63, 102);
        p.body(2065, -0.3, 4.28, -0.268, 28, 374, -16, 52, -107, 127, -39, 73);
        p.body(2066, 0.01, 4.23, -0.39, 41, 370, 4, 58, -109, 128, -16, 52);
        p.body(2068, 0.646, 3.72, 1.381, 48, 460, 37, 65, -112, 132, -73, 106);
        p.body(2071, 1.05, 3.21, 3.79, 22, 496, 19, 39, -83, 113, 9, 51);
        p.body(2075, 1.39, 2.69, 4.52, -8, 503, -21, 23, -39, 72, -82, 108);
        p.body(2079, 1.77, 1.87, 4.63, -11, 500, 27, 14, 16, 29, -54, 82);
        p.body(2082, 1.94, 0.86, 4.68, -4, 499, 9, 19, 7, 12, -22, 31);
        p.body(2083, 1.98, 0.52, 4.69, 4, 498, 7, 42, -53, 87, -39, 78);
        p.body(2085, 2, 0.66, 4.7, 0, 497, 4, 11, -17, 29, 5, 14);
        p.body(2086, 2, 0.67, 4.7, 0, 497, 3, 9, -16, 28, 5, 13);

        p.blades(2013, -2, -8, -2, -34, -46, 3, -7, -3, 24, -54);
        p.blades(2016, -6, -3, 6, -98, 21, 6, -3, 6, 102, 22);
        p.blades(2018, -3, 6, 5, -146, 7, 1, -7, 5, 57, 39);
        p.blades(2020, 2, -4, 7, -244, 47, 5, -5, 4, 122, 6);
        p.blades(2022, 6, -4, 4, -279, 15, -2, -5, 6, 198, 32);
        p.blades(2024, 5, 3, -6, -230, -26, -5, -4, -2, 256, -31);
        p.blades(2027, -5, -2, -6, -112, -33, 6, -6, -3, 79, -22);
        p.blades(2030, 5, -6, -3, 48, -43, -6, -3, -3, -51, -25);
        p.blades(2032, 6, -4, -5, 74, -36, -5, -6, 4, -43, 24);
        p.blades(2034, -5, 3, -6, 118, -42, 4, -4, 6, 78, 48);
        p.blades(2046, -6, 2, -5, 111, -45, 3, -6, 5, 73, 42);
        p.blades(2051, -3, -7, 4, -58, 28, 4, -6, -4, 56, -30);
        p.blades(2056, 4, -5, 6, 65, 41, -6, -4, -4, -71, -29);
        p.blades(2058, -4, 7, -4, -154, 12, 5, -6, 4, 42, 35);
        p.blades(2061, 6, -2, -6, 56, -31, -6, -4, 4, -70, 33);
        p.blades(2066, 9, 1, 1, 93, 31, -9, 0, -1, -107, -37);
        p.blades(2069, 4, -5, 6, 39, 53, -5, -5, 5, -62, 31);
        p.blades(2073, 2, -6, 5, 67, 9, -4, -4, -6, -72, -48);
        p.blades(2078, -4, -5, -5, -58, -43, 5, -5, 4, 68, 41);
        p.blades(2082, 4, -6, 5, 51, 38, -4, -6, -4, -51, -41);
        p.blades(2086, 3, -8, 3, 58, 47, -3, -7, -4, -54, -31);
        return new FigureClip(
                FLOOR,
                p.tracks,
                Map.of(),
                List.of(
                        new FigureClip.Box(
                                "chest",
                                new float[] {0, 6, 2.4f},
                                new float[] {7, 12, 1},
                                0x4b1432),
                        new FigureClip.Box(
                                "chest", new float[] {0, 5, 3}, new float[] {5, 4, 1}, 0x99f5ff),
                        new FigureClip.Box(
                                "chest",
                                new float[] {0, 5, 3.6f},
                                new float[] {2, 2, .3f},
                                0x882147),
                        new FigureClip.Box(
                                "head",
                                new float[] {0, -6, 3.8f},
                                new float[] {8.4f, 4.5f, 1.1f},
                                0x53217c),
                        new FigureClip.Box(
                                "head",
                                new float[] {-2, -7, 4.3f},
                                new float[] {2, 2, .4f},
                                0x923198),
                        new FigureClip.Box(
                                "head", new float[] {2, -3, 4}, new float[] {2, 4, .7f}, 0x44166c),
                        new FigureClip.Box(
                                "hips", new float[] {0, 0, 0}, new float[] {8.4f, 4, 5}, 0x261938)),
                colors(0x63268d, 0xc6bbe6),
                Map.of("blade_r", "arc", "blade_l", "wand"));
    }

    private static Map<String, Integer> colors(int head, int legs) {
        return Map.of(
                "head", head, "chest", 0x1e1731, "arm_r", 0x272045, "arm_l", 0x272045, "leg_r",
                legs, "leg_l", legs, "foot_r", 0x231739, "foot_l", 0x231739);
    }

    private static FigureClip knight() {
        var s = new BeamEscape();
        s.body(2013, -1.6, 1.55, 1.2, 0, 176, -12, 9, -29, 46, 8, 16);
        s.body(2024, -1.6, 1.61, 1.2, 0, 160, -17, 9, -25, 44, 10, 17);
        s.body(2032, -1.6, 1.57, 1.2, 0, 111, -24, 14, -35, 54, 8, 21);
        s.body(2035, -1.55, 1.64, 1.15, -7, 93, 8, -9, -48, 66, 17, 14);
        s.body(2048, -1.55, 1.53, 1.15, 1, 86, -9, 12, -34, 56, 12, 17);
        s.body(2057, -1.55, 1.62, 1.15, 0, 74, -13, 14, -43, 68, 16, 14);
        s.body(2063, -1.48, 1.52, 1.1, -6, 61, 23, -28, -49, 68, 17, 18);
        s.body(2068, -1.43, 1.46, 1.1, 12, 119, 46, -17, -77, 91, 21, 16);
        s.body(2073, -1.5, 1.37, 1.19, 7, 174, 46, 24, -63, 81, 19, 18);
        s.body(2086, -1.5, 1.4, 1.19, 5, 172, 43, 20, -59, 78, 16, 20);
        s.blades(2013, -4, -6, -4, -52, -25, 5, -5, -2, 0, 0);
        s.blades(2026, -5, -4, -4, -28, -22, 6, -2, -4, 0, 0);
        s.blades(2035, -3, -7, 3, -61, 38, 4, -6, -3, 0, 0);
        s.blades(2056, -3, -6, 5, -49, 34, 4, -6, -2, 0, 0);
        s.blades(2064, -5, -4, 4, -62, 36, 2, 8, -2, 0, 0);
        s.blades(2072, 3, -6, 5, 49, 35, 4, 1, -8, 0, 0);
        s.blades(2086, 4, -6, 4, 51, 39, 5, 0, -7, 0, 0);
        for (int f = 2013; f <= 2088; f += 3) {
            double wave = Math.sin((f - 2013) * .17);
            double rise = Math.max(0, 1 - Math.abs(f - 2061) / 14.);
            s.key(
                    "east",
                    f,
                    22 - 12 * rise,
                    -3 + wave * 3 - rise * 10,
                    -21 * rise,
                    new Quaternionf().rotationY(.4f));
            s.key("west", f, -22, -3 - wave * 3 - rise * 14, 0, new Quaternionf().rotationY(-.4f));
        }
        return new FigureClip(
                FLOOR,
                s.tracks,
                Map.of("east", "chest", "west", "chest"),
                List.of(),
                colors(0x141125, 0x534a69),
                Map.of(
                        "head", "mask", "chest", "mail", "blade_r", "scythe", "east", "jaws",
                        "west", "jaws"));
    }
}
