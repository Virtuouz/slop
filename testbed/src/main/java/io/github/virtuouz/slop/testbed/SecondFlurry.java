package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.HashMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** S020–022. Stage north is +Z in model pixels. Y increases downwards from the floor. */
final class SecondFlurry {
    private static final float DEG = (float) Math.PI / 180;

    // Hips x, y, z, facing from north, pitch, bank. Keep the pivot unwrapped.
    private static final float[][] RUNNER = {
        {678, -3, -11, -6, -35, 24, -14},
        {681, -1, -9, -1, -22, 28, -8},
        {684, 1, -10, 1, 36, 12, 5},
        {689, 2, -10, 2, 60, 17, 8},
        {692, 0, -9, 2, -10, 22, -6},
        {695, -2, -7, 3, -60, 39, -15},
        {700, -1, -8, 3, -45, 33, -14},
        {704, 0, -11, 6, 15, 6, 2},
        {706, 1, -10, 8, 45, 10, 7},
        {709, 0, -8, 10, -15, 32, -12},
        {712, -1, -7, 11, -48, 42, -20},
        {722, -1, -7.5f, 11, -43, 39, -18},
        {738, -1, -7, 11, -51, 42, -19},
        {741, 0, -8, 11, -14, 28, -5},
        {743, 1, -9, 11, 14, 19, 6},
        {746, -1, -7, 11, -44, 40, -17},
        {749, 0, -7, 11, -38, 40, -17},
        {752, 1, -8, 11, -5, 31, -8},
        {755, 0, -7, 11, -22, 38, -18},
        {758, 3, -9, 14, 60, 19, 4},
        {760, 6, -10, 17, 156, 17, 7},
        {762, 8, -8, 20, 259, 25, -4},
        {765, 11, -7, 22, 358, 39, -23},
        {768, 12, -6, 23, 406, 21, -38},
        {775, 12, -6, 23, 402, 24, -35},
        {780, 12, -6, 23, 404, 23, -33},
        {784, 12, -7, 23, 385, 32, -28},
        {788, 12, -8, 23, 374, 34, -15},
        {791, 12, -8, 23, 377, 27, -10},
        {794, 11, -9, 22, 393, -10, 9}
    };

    private static final float[][] KNIGHT = {
        {678, 5, -25, 48, 210, 10, 14},
        {681, 4, -24, 46, 196, 5, 9},
        {686, 3, -28, 44, 183, 9, -4},
        {692, 3, -28, 44, 170, 11, 5},
        {700, 3, -27, 44, 180, 5, 0},
        {703, 4, -31, 45, 194, -9, 8},
        {707, 3, -30, 45, 182, 4, 1},
        {710, 2, -31, 46, 166, -7, -8},
        {716, 3, -30, 46, 180, 4, 1},
        {722, 3, -31, 46, 206, 1, 5},
        {727, 3, -30, 46, 163, 10, -6},
        {732, 3, -31, 46, 200, 1, 7},
        {738, 3, -30, 46, 179, 5, 0},
        {742, 4, -31, 46, 188, -6, 7},
        {746, 3, -30, 46, 176, 3, -3},
        {749, 3, -30, 46, 179, 1, -1},
        {751, 4, -32, 47, 190, -23, 8},
        {754, 6, -34, 49, 203, -14, -51},
        {757, 14, -36, 55, 211, 3, -78},
        {761, 49, -43, 69, 223, 8, -65},
        {765, 80, -41, 82, 228, 13, -41},
        {769, 96, -41, 89, 226, 16, -16},
        {774, 103, -37, 92, 219, 8, 5},
        {782, 105, -39, 93, 220, 3, 0},
        {791, 105, -38, 93, 222, 5, -2},
        {794, 105, -38, 93, 219, 3, 1}
    };

    // Fist from neck, then point azimuth and elevation. The second edge counters the first.
    private static final float[][] EDGE = {
        {678, 8, -2, 5, 105, 14},
        {681, 6, 8, 6, 120, -19},
        {683, -3, 7, 8, -64, -11},
        {685, 6, 3, 10, 32, 16},
        {688, 11, 1, 3, 77, 12},
        {690, 11, 3, 1, 91, 8},
        {692, 8, 5, 8, 53, 0},
        {694, -4, 6, 9, -61, -24},
        {696, -1, 8, 5, -92, -27},
        {699, 3, 8, 5, -22, -42},
        {701, 0, 10, 6, -41, -61},
        {703, 4, 3, 9, 4, 63},
        {705, 8, -2, 5, 67, 71},
        {707, 10, 5, 1, 92, 8},
        {709, 4, 9, 7, 5, -66},
        {712, -2, 7, 7, -58, -37},
        {719, 0, 7, 8, -30, -42},
        {729, 0, 8, 7, -51, -45},
        {738, -1, 8, 7, -53, -35},
        {740, -4, 7, 9, -79, -13},
        {742, 6, 2, 10, 28, 49},
        {743, 8, 0, 6, 60, 51},
        {745, -2, 8, 8, -65, -32},
        {746, -5, 6, 7, -94, -15},
        {748, 3, 5, 10, 16, 31},
        {749, 1, 7, 8, -53, -10},
        {750, 1, 7, 8, -58, -16},
        {752, 6, 2, 9, 18, 44},
        {754, 10, 3, 4, 71, 25},
        {756, 8, 7, 4, 95, -15},
        {758, 10, 3, -3, 119, -9},
        {760, 1, 3, -11, 172, 0},
        {761, -4, 3, -11, 208, -16},
        {762, -11, 4, -4, 254, -21},
        {764, -6, 4, 9, 321, 10},
        {765, 2, 7, 10, 368, 32},
        {766, 7, 3, 8, 402, 42},
        {768, 10, -5, 1, 456, 64},
        {774, 10, -5, 1, 460, 61},
        {780, 10, -5, 1, 457, 62},
        {782, 5, -4, 6, 349, 49},
        {783, 3, -5, 7, 335, 52},
        {785, 9, -4, 4, 460, 59},
        {786, 9, 0, 2, 492, 29},
        {787, 7, 3, -5, 562, 6},
        {788, 2, 7, -8, 618, -14},
        {790, 1, 9, -6, 625, -37},
        {794, 6, 8, -4, 639, -53}
    };

    private static final float[][] COUNTER = {
        {678, -9, 2, -4, -112, 4},
        {681, -4, 6, 6, 66, -18},
        {685, -9, 7, -3, -105, -28},
        {690, -6, 8, 2, -89, -22},
        {693, -5, 7, 7, -13, -41},
        {695, -3, 7, 5, 96, -8},
        {700, -6, 8, 4, 99, -16},
        {703, -9, 7, -2, 226, -27},
        {706, -7, 8, 1, 255, -18},
        {709, -3, 6, 6, 350, -12},
        {711, -1, 7, 6, 444, -6},
        {722, -2, 7, 6, 458, -10},
        {738, -2, 7, 6, 450, -3},
        {741, -5, 8, 5, 460, -14},
        {744, -8, 6, 7, 360, 12},
        {746, -4, 6, 6, 430, -6},
        {748, -4, 7, 6, 461, -5},
        {755, -3, 7, 5, 455, -3},
        {758, -6, 6, 7, 340, 3},
        {760, 7, 5, 5, 428, -2},
        {762, 7, 6, -7, 499, 3},
        {764, -6, 7, -4, 601, -9},
        {766, -6, 7, 6, 693, -13},
        {769, -1, 8, 6, 819, -5},
        {779, 0, 8, 5, 845, -6},
        {784, -5, 8, 1, 766, -54},
        {788, -7, 9, 0, 651, -61},
        {794, -7, 8, 4, 680, -35}
    };

    // Two vertical revolutions. Send the hook behind the head on the far half.
    private static final float[][] HOOK = {
        {678, -9, -2, 1, -89, 78},
        {681, -9, 1, -4, -68, 51},
        {687, -8, 6, -5, -48, 10},
        {695, -7, 8, -6, -36, -18},
        {702, -7, 6, -6, -39, -8},
        {708, -9, 5, -4, -51, 6},
        {716, -8, 6, -5, -62, -15},
        {719, -9, 1, -5, -69, 41},
        {721, -6, -3, -4, -48, 89},
        {724, -3, 3, -6, -9, 170},
        {727, -6, 8, -5, -25, 263},
        {729, -10, 4, -4, -64, 353},
        {732, -8, -2, -4, -68, 445},
        {735, -5, 2, -7, -18, 553},
        {738, -8, 7, -5, -46, 687},
        {743, -8, 6, -6, -52, 703},
        {749, -8, 7, -5, -50, 699},
        {752, -8, 8, -4, -68, 697},
        {756, -4, 9, -6, -75, 679},
        {761, -5, 8, -6, -43, 672},
        {767, -8, 6, -5, -34, 689},
        {774, -10, 6, 0, -43, 701},
        {791, -9, 7, 0, -51, 704},
        {794, -8, 6, -1, -45, 701}
    };

    // Planted soles in court space. The lead foot changes twice during the pivot.
    private static final float[][] RIGHT = {
        {678, 7, -4, -8}, {681, 6, 0, -5}, {701, 6, 0, -5}, {705, 6, -3, 0}, {710, 5, 0, 5},
        {756, 5, 0, 5}, {760, 1, -4, 13}, {763, 6, 0, 23}, {766, 8, -2, 22}, {769, 15, 0, 16}
    };
    private static final float[][] LEFT = {
        {678, -6, -2, 6},
        {681, -5, 0, 6},
        {699, -5, 0, 6},
        {702, -5, -3, 12},
        {705, -5, 0, 17},
        {758, -5, 0, 17},
        {761, 11, -3, 16},
        {764, 12, 0, 30}
    };

    private static float slope(float[] a, float[] b, int i) {
        return (b[i] - a[i]) / (b[0] - a[0]);
    }

    private static float tangent(float[][] rows, int n, int i) {
        if (n == 0 || n == rows.length - 1) return 0;
        float a = slope(rows[n - 1], rows[n], i), b = slope(rows[n], rows[n + 1], i);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    // Avoid overshooting a planted sole or a two-frame wrist reversal.
    private static float[] sample(float[][] rows, float f) {
        int n = 0;
        while (n + 1 < rows.length && rows[n + 1][0] <= f) n++;
        if (n == rows.length - 1 || f <= rows[n][0]) return rows[n];
        float[] a = rows[n], b = rows[n + 1], out = new float[a.length];
        float dt = b[0] - a[0], u = (f - a[0]) / dt;
        for (int i = 1; i < a.length; i++) {
            float blend = u * u * (3 - 2 * u);
            out[i] =
                    a[i]
                            + blend * (b[i] - a[i])
                            + dt
                                    * u
                                    * (1 - u)
                                    * ((1 - u) * tangent(rows, n, i) - u * tangent(rows, n + 1, i));
        }
        return out;
    }

    private static Vector3f xyz(float[] a) {
        return new Vector3f(a[1], a[2], a[3]);
    }

    private static Quaternionf turn(float[] body, float weight) {
        return new Quaternionf()
                .rotateZ(body[6] * DEG * weight)
                .rotateY((body[4] + 180) * DEG)
                .rotateX(body[5] * DEG * weight);
    }

    static Map<String, Limb> pose(float f, boolean knight) {
        var parts = new HashMap<String, Limb>();
        var track = knight ? KNIGHT : RUNNER;
        var body = sample(track, f);
        var hips = xyz(body);
        var hip = turn(sample(track, f + 1), knight ? 0.85f : 0.35f);
        var chest = turn(body, 1);
        var waist = Bend.torso(hip, turn(sample(track, f + .45f), .72f), chest);
        var neck = Stance.neck(hips, chest, waist);
        parts.put("hips", new Limb(hips, hip, Bend.NONE));
        if (!knight) {
            float settle = Math.clamp((f - 759) / 9, 0, 1);
            parts.put(
                    "warm",
                    new Limb(
                            hip.transform(new Vector3f(-3, -2, 3)).add(hips),
                            new Quaternionf()
                                    .rotateY((body[4] + 142 - 33 * settle) * DEG)
                                    .rotateX((86 + 17 * settle) * DEG),
                            Bend.NONE));
        }
        parts.put("chest", new Limb(neck, chest, waist));
        float look = knight ? 180 : 0;
        if (f > 756) look += 49 * Math.min(1, (f - 756) / 9);
        float headYaw =
                body[4] + Math.clamp((float) Math.IEEEremainder(look - body[4], 360), -30, 30);
        if (!knight && f >= 756 && f <= 765) headYaw = sample(track, f + .4f)[4];
        var head =
                new Quaternionf()
                        .rotateZ(body[6] * DEG * (knight ? .9f : .72f))
                        .rotateY((headYaw + 180) * DEG)
                        .rotateX(body[5] * DEG * .34f);
        parts.put("head", new Limb(neck, head, Bend.NONE));
        for (int side : new int[] {-1, 1}) {
            String end = side < 0 ? "_r" : "_l";
            var stroke = sample(knight ? HOOK : side < 0 ? EDGE : COUNTER, f);
            var shoulder = chest.transform(new Vector3f(5 * side, 2, 0)).add(neck);
            var goal =
                    knight && side > 0
                            ? chest.transform(new Vector3f(8, 10, -4)).add(neck)
                            : xyz(stroke).add(neck);
            var pole = chest.transform(new Vector3f(side * .55f, .7f, 1));
            var arm = Limb.reach(shoulder, goal, Skeleton.ARM, 4, true, pole, side);
            parts.put("arm" + end, arm);
            var fist = Skeleton.fist(arm, side);
            var blade =
                    new Quaternionf()
                            .rotateY(stroke[4] * DEG)
                            .rotateX((90 + stroke[5]) * DEG)
                            .rotateY(90 * DEG);
            if (!knight || side < 0) parts.put("blade" + end, new Limb(fist, blade, Bend.NONE));
            var thigh = hip.transform(new Vector3f(side * 1.9f, 0, 0)).add(hips);
            var sole =
                    knight
                            ? hip.transform(new Vector3f(side * 4, side < 0 ? 10 : 8, side * 3))
                                    .add(hips)
                            : xyz(sample(side < 0 ? RIGHT : LEFT, f));
            var knee = hip.transform(new Vector3f(side * .64f, 0, -1));
            var leg = Limb.reach(thigh, sole, 12, 6, false, knee, 0);
            parts.put("leg" + end, leg);
            parts.put(
                    "foot" + end,
                    new Limb(
                            leg.point(new Vector3f(0, 9, 0)),
                            knight
                                    ? leg.end()
                                    : new Quaternionf().rotateY((look + 180 - side * 23) * DEG),
                            Bend.NONE));
            if (knight) {
                float[] trail = sample(KNIGHT, f - 2.5f);
                float wave = (f - 681) * .065f + side;
                var jaw =
                        xyz(trail)
                                .add(
                                        new Vector3f(
                                                        side * (23 + 2 * (float) Math.cos(wave)),
                                                        -16 + 3 * (float) Math.sin(wave),
                                                        0)
                                                .rotateY((look - 180) * DEG));
                parts.put(
                        "jaw" + end,
                        new Limb(
                                jaw,
                                new Quaternionf().rotateY((look - 180 + side * 15) * DEG),
                                Bend.NONE));
            }
        }
        return parts;
    }
}
