package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** S055–056. Absolute 30 Hz pictures with one pickup on either side. */
final class BeamRecovery {
    private static final float PIXELS = 16 / .9375f;
    private static final float[] FLOOR = {0, 80, 0};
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
        rotate("leg_r", f, new Quaternionf(pelvis).rotateZ(rad(11)).rotateX(rad(right)));
        rotate("leg_l", f, new Quaternionf(pelvis).rotateZ(rad(-13)).rotateX(rad(left)));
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
        var p = new BeamRecovery();
        p.body(2084, 3.48, .76, -4, 2, -6, 12, 17, -27, 45, 12, 16);
        p.body(2086, 3.5, .64, -4, 0, 0, 4, 9, -15, 23, 6, 6);
        p.body(2091, 3.5, .68, -4, 0, 0, 0, 3, -9, 11, 4, 3);
        p.body(2156, 3.5, .68, -4, 0, 0, 0, 4, -9, 11, 4, 3);
        p.body(2238, 3.5, .68, -4, 0, 0, 0, 3, -9, 11, 4, 3);
        p.blades(2084, 5, -5, -5, 17, -31, -4, -6, -3, -44, -36);
        p.blades(2087, 2, -8, -2, 4, -46, -3, -7, -3, -22, -60);
        p.blades(2094, 1, -8, -1, 3, -52, -2, -8, -2, -19, -61);
        p.key("tail", 2084, 1, 0, 3, new Quaternionf().rotateZ(-.24f).rotateX(1.09f));
        return new FigureClip(
                FLOOR,
                p.tracks,
                Map.of("tail", "hips"),
                List.of(
                        new FigureClip.Box(
                                "chest",
                                new float[] {0, 6, 2.4f},
                                new float[] {7, 12, 1},
                                0x8b163e),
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
                colors(0x63268d, 0xf8c4df),
                Map.of("blade_l", "arc", "tail", "wand"));
    }

    private static Map<String, Integer> colors(int head, int legs) {
        return Map.of(
                "head", head, "chest", 0x1e1731, "arm_r", 0x272045, "arm_l", 0x272045, "leg_r",
                legs, "leg_l", legs, "foot_r", 0x231739, "foot_l", 0x231739);
    }

    private static FigureClip knight() {
        var s = new BeamRecovery();

        // Arm stays on the ray while the shoulder starts to unwind.
        s.body(2084, 3.24, 1.89, -.65, -9, 104, -20, 23, -47, 71, 24, 19);
        s.body(2105, 3.24, 1.94, -.65, -8, 104, -20, 21, -44, 68, 22, 20);
        s.body(2144, 3.24, 1.88, -.65, -10, 104, -19, 24, -47, 72, 24, 21);
        s.body(2151, 3.14, 1.78, -.59, 9, 118, 10, -14, -32, 56, 13, 28);
        s.body(2163, 3.11, 1.81, -.58, 15, 127, 11, -19, -52, 66, 7, 23);
        s.body(2181, 3.10, 1.99, -.58, 6, 136, 16, -6, -40, 52, 9, 16);
        s.body(2187, 3.09, 2.04, -.58, 1, 144, 12, 9, -36, 47, 12, 13);
        s.body(2191, 3.13, 2.02, -.62, -8, 151, 23, 18, -34, 48, 6, 15);
        s.body(2196, 3.19, 1.91, -.68, -11, 180, 22, 14, -24, 44, 7, 22);
        s.body(2204, 3.18, 1.98, -.67, -6, 194, 14, 8, -19, 36, 8, 19);
        s.body(2207, 3.17, 2, -.67, 0, 181, -6, 3, -32, 48, 12, 12);
        s.body(2222, 3.17, 1.87, -.67, 2, 180, -9, 7, -42, 54, 9, 16);
        s.body(2237, 3.17, 1.69, -.67, 4, 179, -12, 12, -46, 62, 7, 22);
        s.body(2238, 3.17, 1.77, -.67, 1, 178, -8, 6, -51, 63, 9, 17);
        s.blades(2084, -6, -5, -4, -48, -15, 9, 1, 0, 0, 0);
        s.blades(2144, -6, -5, -4, -51, -15, 9, 1, 0, 0, 0);
        s.blades(2149, 0, -7, -5, -5, -37, 8, 0, 1, 0, 0);
        s.blades(2156, 7, -3, -4, 42, -28, 7, -3, 1, 0, 0);
        s.blades(2172, 7, -2, -5, 36, -14, 6, -5, 2, 0, 0);
        s.blades(2181, 6, -4, -5, 74, -13, 5, -4, 3, 0, 0);
        s.blades(2187, 5, -4, -6, 104, 0, 4, -6, 3, 0, 0);
        s.blades(2189, 3, -5, -7, 96, -18, 5, -6, 3, 0, 0);
        s.blades(2191, 1, -6, -6, 4, -14, 5, -6, 3, 0, 0);
        s.blades(2195, -6, -4, -5, -55, -12, 7, -4, 3, 0, 0);
        s.blades(2205, -5, -6, -4, -67, -10, 5, -5, 4, 0, 0);
        s.blades(2208, -4, -6, -4, -72, -14, 4, -6, 4, 0, 0);
        s.blades(2237, -5, -5, -4, -61, -12, 6, -5, 4, 0, 0);
        s.blades(2238, -6, 0, -5, -119, -9, 7, -3, 3, 0, 0);
        for (int f = 2084; f <= 2238; f += 2) {
            double wave = Math.sin((f - 2084) * .135);
            double spread = 14 + Math.clamp((f - 2150) * .19, 0, 9);
            s.key("east", f, spread, 1 + wave * 2, 5, new Quaternionf().rotationY(.31f));
            s.key("west", f, -spread, 1 - wave * 2, 5, new Quaternionf().rotationY(-.31f));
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

    static double core(int frame) {
        return Math.clamp((2150 - frame) / 6., 0, 1);
    }

    static double mintX(int frame) {
        return 40 + 1.32 * (frame - 2148);
    }

    static double mintSize(int frame) {
        return 6 * Math.clamp(Math.min((frame - 2148) / 8., (2180 - frame) / 8.), 0, 1);
    }
}
