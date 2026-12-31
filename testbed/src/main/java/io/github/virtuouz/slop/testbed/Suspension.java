package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** S015–017. Absolute pictures at 30 Hz, including the next pickup at 594. */
final class Suspension {
    private static final float PIXELS = 16 / .9375f;
    private static final float[] FLOOR = {0, -60, 0};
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
        var p = new Suspension();
        p.body(495, .66, .65, -7, 0, -15, 26, 13, -30, 40, 8, 20);
        p.body(497, .64, .47, -6.8, 0, -32, 61, 52, -68, 89, 26, 22);
        p.body(501, .42, .54, -4.1, 8, 32, 42, 60, 21, 46, -72, 78);
        p.body(504, .34, .46, -2.21, 10, 40, -61, 51, 16, 20, -86, 95);
        p.body(505, .31, .49, -1.82, 7, 18, -62, 38, 14, 22, -76, 99);
        p.body(508, .28, 1.7, -1.16, -8, -30, -22, 6, -71, 104, 24, 30);
        p.body(511, .33, 2.68, -.83, -13, -49, 18, -9, -99, 112, 17, 54);
        p.body(515, .43, 3.54, -.55, -8, -29, 39, -6, -97, 123, -14, 75);
        p.body(518, .52, 3.92, -0.525, 0, 4, 23, 12, -88, 115, -32, 62);
        p.body(521, .59, 4.07, -0.56, -14, 38, 38, 34, -23, 62, -80, 102);
        p.body(524, .66, 4.13, -0.645, -8, 18, -57, 18, 4, 36, -89, 113);
        p.body(527, .7, 4.12, -0.71, 23, 31, 19, -7, -62, 98, -38, 79);
        p.body(530, .72, 4.08, -0.7, 11, 64, -36, 15, -94, 123, -75, 111);
        p.body(533, .72, 4.06, -0.7, 7, 74, -35, 18, -99, 131, -83, 119);
        p.body(542, .72, 4.06, -0.7, 10, 70, -34, 25, -104, 133, -89, 122);
        p.body(548, .72, 4.06, -0.7, 6, 75, -35, 17, -98, 130, -82, 119);
        p.body(561, .72, 4.06, -0.7, 11, 69, -34, 26, -105, 134, -91, 124);
        p.body(566, .65, 4.05, -0.71, 20, 34, -41, 10, -83, 119, -53, 78);
        p.body(570, .44, 4.02, -0.78, -12, 8, 25, 15, -71, 97, -23, 57);
        p.body(574, .26, 3.97, -0.9, -50, 18, -48, 31, -42, 79, -77, 99);
        p.body(579, .17, 3.86, -1.03, -75, 5, -60, 32, -31, 70, -76, 111);
        p.body(583, .12, 3.69, -1.06, -85, -15, -41, 37, -37, 75, -90, 122);
        p.body(584, .11, 3.12, -1.115, -71, -20, -31, 50, -51, 88, -91, 108);
        p.body(586, .16, 1.16, -1.555, -28, -37, 23, 69, -87, 98, -44, 73);
        p.body(587, .22, .44, -1.68, -8, -29, 36, 73, -86, 113, 2, 26);
        p.body(588, .26, .32, -1.8, 1, -21, 33, 81, -98, 124, 24, 18);
        p.body(591, .31, .39, -1.92, -5, -15, 22, 68, -83, 112, 28, 17);
        p.body(594, .34, .46, -1.96, -7, -12, 16, 57, -78, 102, 27, 17);

        p.blades(495, 2, -8, -2, 69, -32, -3, -7, -2, -47, 21);
        p.blades(497, -6, -2, 6, -132, 21, 6, -3, 6, 119, 22);
        p.blades(499, -3, 5, 6, -91, 7, 1, -7, 5, 57, 39);
        p.blades(501, 2, -4, 7, -22, 47, 5, -5, 4, 122, 6);
        p.blades(503, 6, -4, 4, 104, 15, -2, -5, 6, -123, 32);
        p.blades(505, -5, -5, 5, -47, 4, -7, -4, -2, -62, -31);
        p.blades(507, 4, 5, 6, 136, 9, -6, -6, -3, -32, -22);
        p.blades(511, 5, 7, 2, 149, 17, -7, -3, -3, -51, -25);
        p.blades(518, 5, 6, 4, 156, 16, -6, -6, -1, -29, -25);
        p.blades(520, 7, 2, 4, 128, 8, -4, -4, -6, -22, -42);
        p.blades(521, 3, -4, 7, 31, 36, -5, 2, -5, -47, -57);
        p.blades(523, -6, -2, 6, -94, 12, -5, 4, -4, -105, -30);
        p.blades(524, 7, 2, 4, 106, 25, -8, 2, -1, -84, -9);
        p.blades(525, 1, 6, 6, 204, 11, -6, -3, 3, -23, -14);
        p.blades(527, 5, 6, 4, 148, 14, -7, -4, 1, -38, -23);
        p.blades(529, 6, 3, 4, 128, 19, -5, -4, 4, -47, -15);
        p.blades(531, 6, -5, 3, 67, -13, 5, -6, 6, 92, 14);
        p.blades(533, 6, -6, 3, 77, -8, 4, -7, 5, 82, -18);
        p.blades(541, 5, -7, 2, 102, 4, 3, -6, 6, 96, -8);
        p.blades(548, 7, -4, 2, 75, -8, 5, -6, 5, 80, -20);
        p.blades(560, 5, -7, 3, 105, 1, 3, -6, 6, 96, -8);
        p.blades(565, 4, -7, 2, 52, -22, -2, -7, 5, 73, 24);
        p.blades(570, 5, -6, -2, 26, -33, -5, -5, 3, -53, 23);
        p.blades(574, 4, -6, -2, 11, -38, -3, -6, 5, -14, 7);
        p.blades(583, 2, -7, -3, 3, -39, -3, -6, 6, -6, 23);
        p.blades(585, 1, -6, 6, 14, 30, -5, -4, 5, -21, 44);
        p.blades(587, 7, -2, 4, 79, 24, -7, -3, 2, -76, 10);
        p.blades(589, 8, -1, 3, 98, 18, -8, -2, 1, -88, -6);
        p.blades(594, 7, -3, 4, 105, 14, -7, -3, 2, -85, -7);

        for (int[] k :
                new int[][] {
                    {495, 65},
                    {504, 105},
                    {518, 42},
                    {530, 77},
                    {561, 77},
                    {570, 12},
                    {578, -67},
                    {584, -88},
                    {589, -16},
                    {594, 10}
                }) {
            // Swing the fitting out along the hip as the folded knees turn.
            boolean folded = k[0] == 530 || k[0] == 561;
            p.key(
                    "tail",
                    k[0],
                    0,
                    1,
                    3,
                    new Quaternionf()
                            .rotationY(folded ? rad(-72) : 0)
                            .rotateZ(rad(k[1]))
                            .rotateX(folded ? .12f : .38f));
        }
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
                Map.of("blade_r", "arc", "blade_l", "arc", "tail", "wand"));
    }

    private static Map<String, Integer> colors(int head, int legs) {
        return Map.of(
                "head", head, "chest", 0x1e1731, "arm_r", 0x272045, "arm_l", 0x272045, "leg_r",
                legs, "leg_l", legs, "foot_r", 0x231739, "foot_l", 0x231739);
    }

    private static FigureClip knight() {
        var s = new Suspension();
        s.body(495, 0, 1.38, 0, 0, 176, -12, 9, -29, 46, 8, 16);
        s.body(505, 0, 1.41, 0, 0, 178, -9, 9, -25, 44, 10, 17);
        s.body(509, -.04, 1.46, .13, -4, 174, 14, -8, -40, 63, 19, 13);
        s.body(518, -.06, 1.32, .18, 0, 171, 3, -19, -47, 64, 13, 21);
        s.body(533, -.08, 1.28, .19, 2, 164, 8, -24, -38, 53, 15, 19);
        s.body(548, -.08, 1.31, .19, 0, 165, 4, -26, -39, 55, 11, 23);
        s.body(563, -.08, 1.28, .19, 1, 164, 9, -24, -37, 52, 16, 19);
        s.body(570, -.06, 1.33, .18, 6, 149, 37, -12, -47, 62, 17, 18);
        s.body(577, -.05, 1.41, .17, 10, 170, 40, 12, -69, 78, 23, 15);
        s.body(583, -.03, 1.48, .16, 4, 198, 28, 18, -74, 84, 26, 18);
        s.body(587, -.04, 1.56, .29, -6, 195, 9, -9, -52, 59, 19, 17);
        s.body(594, -.09, 1.52, .36, 1, 186, -11, 8, -48, 62, 16, 20);
        s.blades(495, -4, -6, -4, -52, -25, 5, -5, -2, 0, 0);
        s.blades(508, -5, -4, -4, -28, -22, 6, -2, -4, 0, 0);
        s.blades(520, -3, -7, -3, 42, -38, 4, -6, -3, 0, 0);
        s.blades(534, -3, -7, -4, 75, -32, 4, -6, -2, 0, 0);
        s.blades(561, -4, -6, -3, 65, -39, 6, -5, -2, 0, 0);
        s.blades(569, -5, -4, -5, 12, -53, 7, -3, -3, 0, 0);
        s.blades(574, -7, 1, -4, -105, 18, 5, -3, 5, 0, 0);
        s.blades(580, -8, 2, -3, -124, 12, 5, -5, 4, 0, 0);
        s.blades(583, -7, 1, -5, -126, 9, 6, -4, 2, 0, 0);
        s.blades(588, -8, 1, -3, -97, -20, 6, -6, 1, 0, 0);
        s.blades(594, -8, 0, -3, -92, -9, 5, -5, 3, 0, 0);
        for (int f = 495; f <= 595; f += 5) {
            double wave = Math.sin((f - 495) * .17);
            s.key("east", f, 19, 1 + wave * 2, 0, new Quaternionf().rotationY(.4f));
            s.key("west", f, -19, 1 - wave * 2, 0, new Quaternionf().rotationY(-.4f));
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
