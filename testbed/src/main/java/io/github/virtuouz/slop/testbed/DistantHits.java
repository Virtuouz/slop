package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** S023 and S024. Draw on the production frame clock, including the adjoining poses. */
final class DistantHits {
    static final int FIRST = 788;

    // Frame, world foot mark, heading clockwise from north. The lens has its own track.
    static final float[][] RUNNER = {
        {788, 2.1f, 80, 5, 6},
        {791, 2.1f, 80, 5, 6},
        {794, 2.09f, 80.04f, 5.34f, 4},
        {798, 2.06f, 80, 5.5f, 4},
        {803, 2.06f, 80, 5.5f, 4},
        {805, 1.78f, 80.05f, 5.64f, 8},
        {808, .12f, 80.26f, 6.18f, 19},
        {811, -.47f, 80.13f, 6.39f, 30},
        {814, -.56f, 80, 6.45f, 26},
        {818, -.5f, 80, 6.45f, 22},
        {829, -.48f, 80, 6.45f, 22},
        {881, -.48f, 80, 6.45f, 22},
        {885, -.39f, 80, 6.24f, 22},
        {891, -.13f, 80, 5.62f, 22},
        {897, .16f, 80, 4.93f, 22},
        {900, .32f, 80, 4.55f, 22},
        {903, .48f, 80, 4.17f, 22}
    };
    static final float[][] KNIGHT = {
        {788, 2.85f, 81, -1.5f, 186}, {803, 2.85f, 81.08f, -1.5f, 186},
        {820, 2.85f, 81, -1.5f, 202}, {829, 2.85f, 81.02f, -1.5f, 202},
        {858, 2.85f, 80.76f, -1.5f, 202}, {881, 2.85f, 80.84f, -1.5f, 202},
        {898, 2.85f, 80.79f, -1.5f, 202}
    };

    record Mark(Vec3 feet, float heading) {}

    static Mark mark(float[][] keys, float frame) {
        int i = 0;
        while (i + 1 < keys.length && keys[i + 1][0] <= frame) i++;
        float[] a = keys[i], b = keys[Math.min(i + 1, keys.length - 1)];
        float u = a == b ? 0 : Math.max(0, (frame - a[0]) / (b[0] - a[0]));
        var feet = new Vec3(a[1], a[2], a[3]).lerp(new Vec3(b[1], b[2], b[3]), u);
        return new Mark(feet, a[4] + (b[4] - a[4]) * u);
    }

    private final Map<String, List<float[]>> tracks = new HashMap<>();

    private void key(
            String name, int f, float x, float y, float z, float pitch, float yaw, float roll) {
        float d = (float) (Math.PI / 180);
        var q = new Quaternionf().rotationYXZ(yaw * d, pitch * d, roll * d);
        tracks.computeIfAbsent(name, k -> new ArrayList<>())
                .add(new float[] {f, x, y, z, q.x, q.y, q.z, q.w});
    }

    private void turn(String name, int f, float pitch, float yaw, float roll) {
        key(name, f, 0, 0, 0, pitch, yaw, roll);
    }

    private void body(int f, float height, float pitch, float twist, float bank, float pelvis) {
        key("hips", f, 0, -height, 0, pitch * .18f, pelvis, bank * .55f);
        turn("waist", f, pitch * .65f, (twist + pelvis) / 2, bank * .82f);
        turn("chest", f, pitch, twist, bank);
        turn("head", f, pitch * .45f, twist * .28f, bank * .72f);
    }

    private void legs(int f, int right, int bendR, int left, int bendL, int swing) {
        turn("leg_r", f, right, 0, swing + 5);
        turn("leg_l", f, left, 0, swing - 5);
        turn("knee_r", f, bendR, 0, 0);
        turn("knee_l", f, bendL, 0, 0);
    }

    private void arms(int f, int right, int spreadR, int left, int spreadL, int fold) {
        turn("arm_r", f, right, 0, spreadR);
        turn("arm_l", f, left, 0, -spreadL);
        turn("elbow_r", f, -fold, 0, 0);
        turn("elbow_l", f, -fold, 0, 0);
    }

    // Validate the drawing through the same reader as the inline figure command.
    private FigureClip pack(Map<String, String> parents) {
        var drawing =
                Map.of(
                        "origin",
                        new float[3],
                        "tracks",
                        tracks,
                        "parents",
                        parents,
                        "boxes",
                        List.of(),
                        "colors",
                        Map.of(),
                        "props",
                        Map.of());
        return FigureClip.read(new Gson().toJson(drawing));
    }

    static FigureClip hurt() {
        var p = new DistantHits();
        // The two points lag behind the checks, then the warm end streams behind the run.
        p.turn("blade_r", 788, 54, 12, 31);
        p.turn("blade_r", 792, 64, 9, 28);
        p.turn("blade_r", 797, 85, 0, 73);
        p.turn("blade_r", 803, 91, 0, 67);
        p.turn("blade_r", 809, 69, 0, 104);
        p.turn("blade_r", 814, 77, 0, 60);
        p.turn("blade_r", 823, 85, 0, 12);
        p.turn("blade_r", 881, 85, 0, 12);
        p.turn("blade_r", 889, 85, 0, 17);
        p.turn("blade_r", 898, 81, 0, 9);
        p.turn("blade_l", 788, 53, 0, -19);
        p.turn("blade_l", 797, 116, 0, 63);
        p.turn("blade_l", 803, 116, 0, 61);
        p.turn("blade_l", 810, 62, 0, -13);
        p.turn("blade_l", 815, 43, 0, -38);
        p.turn("blade_l", 825, 68, 0, 54);
        p.turn("blade_l", 881, 67, 0, 54);
        p.turn("blade_l", 891, 79, 0, 26);
        p.body(788, 9, 28, 33, 23, 13);
        p.body(791, 9.8f, 22, 25, 18, 10);
        p.body(794, 11, -34, -23, -9, -12);
        p.body(798, 11.8f, -9, -52, -4, -28);
        p.body(803, 11.9f, 1, -45, 0, -25);
        p.body(806, 10, -15, 23, 38, 16);
        p.body(809, 9, -9, 37, 81, 24);
        p.body(812, 8, 18, 32, 52, 18);
        p.body(815, 8.8f, 32, 19, 18, 5);
        p.body(820, 11.5f, 10, -33, -4, -15);
        p.body(829, 11.9f, 4, -46, -2, -21);
        p.body(855, 11.8f, 2, -49, 1, -22);
        p.body(881, 11.9f, 5, -43, -1, -18);
        p.legs(788, -66, 67, 10, 33, 0);
        p.legs(794, -28, 42, -24, 18, 0);
        p.legs(800, -6, 10, 1, 6, 0);
        p.legs(804, -7, 13, 0, 8, 0);
        p.legs(809, -47, 28, 13, 37, 78);
        p.legs(812, -54, 54, 6, 58, 39);
        p.legs(815, -40, 69, -39, 79, 10);
        p.legs(820, -16, 26, -5, 21, 0);
        p.legs(829, -10, 9, 3, 5, 0);
        p.legs(881, -10, 9, 3, 5, 0);
        p.arms(788, -23, 38, 15, 22, 22);
        p.arms(795, -38, 58, -24, 53, 13);
        p.arms(802, 3, 31, 14, 28, 21);
        p.arms(809, 15, 73, -45, 4, 14);
        p.arms(815, 37, 50, -27, 31, 40);
        p.arms(822, 18, 12, 23, 10, 13);
        p.arms(881, 17, 10, 20, 10, 12);
        for (int f = 885; f <= 903; f += 6) {
            boolean right = (f - 885) % 12 == 0;
            int side = right ? 1 : -1;
            p.body(f, 10.4f, 28, side * 9 - 12, side * 5, -side * 12);
            p.legs(f, right ? -43 : 19, right ? 25 : 27, right ? 19 : -43, right ? 27 : 25, 0);
            p.arms(f, right ? 58 : 12, 19, right ? 12 : 58, 18, 16);
            if (f == 903) break;
            p.body(f + 3, 11.3f, 34, -side * 4, 0, -side * 4);
            p.legs(
                    f + 3,
                    right ? -16 : -24,
                    right ? 28 : 87,
                    right ? -24 : -16,
                    right ? 87 : 28,
                    0);
        }
        return p.pack(Map.of());
    }

    static FigureClip beam() {
        var s = new DistantHits();
        s.turn("blade_r", 788, 5, 0, 67);
        s.turn("blade_r", 808, 9, 0, 78);
        s.turn("blade_r", 829, 5, 0, 69);
        s.turn("blade_r", 866, -5, 0, 77);
        s.turn("blade_r", 899, 0, 0, 84);
        s.body(788, 12, 9, 18, 7, 4);
        s.body(802, 12, -4, 9, -3, 2);
        s.body(829, 12, 5, 7, 2, 0);
        s.body(859, 12, -7, 1, 0, -6);
        s.body(881, 12, -2, -9, -3, -12);
        s.body(897, 12, 16, -47, -12, -28);
        s.legs(788, -41, 62, 4, 27, 0);
        s.legs(829, -32, 50, 1, 21, 0);
        s.legs(860, -14, 28, 4, 13, 0);
        s.legs(897, -47, 65, 19, 27, 0);
        s.arms(788, 2, 32, -8, 47, 17);
        s.arms(829, 9, 24, 0, 34, 19);
        s.arms(859, 12, 37, -81, 51, 25);
        s.arms(881, 16, 40, -129, 16, 18);
        s.arms(898, -28, 35, -63, 31, 26);
        for (int side : new int[] {-1, 1}) {
            String jaw = side < 0 ? "west" : "east";
            s.key(jaw, 788, side * 17, 2 + side * 3, 0, 0, side * 14, side * 9);
            s.key(jaw, 810, side * 21, -side * 2, -2, 4, side * 19, -side * 6);
            s.key(jaw, 829, side * 21, side * 2, -1, 9, side * 10, side * 4);
            s.key(jaw, 858, side * 19, -5 - side * 2, -3, 3, side * 12, 0);
            s.key(jaw, 868, side * 12, -14 + side, -5, 6, side * 8, side * 6);
            s.key(jaw, 876, side * .15f, -23, -7, 8, 0, 0);
            s.key(jaw, 890, side * .15f, -29, -10, 12, 0, 0);
            s.key(jaw, 900, side * .15f, -28, -43, 13, 0, 0);
        }
        return s.pack(Map.of("west", "head", "east", "head"));
    }

    private DistantHits() {}
}
