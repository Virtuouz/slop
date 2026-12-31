package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.joml.Quaternionf;

/** S07. Keep the free shaft and feet on the same picture clock as the two player rigs. */
record VaultDrawing(
        float[][] runner,
        float[][] knight,
        float[][] slip,
        float[][] orbit,
        float[][] pole,
        float[][] nearJaw,
        float[][] farJaw) {
    static VaultDrawing load() {
        try (var in =
                new InputStreamReader(
                        Objects.requireNonNull(
                                VaultDrawing.class.getResourceAsStream("/stage/s07-poses.json")),
                        StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, VaultDrawing.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static float[] sample(float[][] keys, float frame) {
        int i = 0;
        while (i + 1 < keys.length && frame >= keys[i + 1][0]) i++;
        var a = keys[i];
        var b = keys[Math.min(i + 1, keys.length - 1)];
        float u = a == b ? 0 : Math.max(0, (frame - a[0]) / (b[0] - a[0]));
        var value = a.clone();
        for (int j = 1; j < a.length; j++) value[j] += (b[j] - a[j]) * u;
        return value;
    }

    float[] escape(float frame) {
        var root = sample(runner, frame);
        if (frame > 644 && frame < 675) {
            float t = (frame - 644) / 31;
            // A very fast push, then float through the bank before the drop.
            float u = t + .22f * (float) Math.sin(2 * Math.PI * t) / 2;
            root[2] += 4 * 2.45f * u * (1 - u);
        }
        return root;
    }

    static Quaternionf turn(float yaw, float pitch, float roll) {
        return new Quaternionf()
                .rotationYXZ(
                        (float) Math.toRadians(yaw),
                        (float) Math.toRadians(pitch),
                        (float) Math.toRadians(roll));
    }

    static FigureClip figure(float[][] poses) {
        Map<String, List<float[]>> tracks = new HashMap<>();
        for (float[] p : poses) {
            float f = p[0], twist = p[2], lean = p[3], bank = p[4];
            key(tracks, "hips", f, -p[1], turn(0, 0, bank * .3f));
            key(tracks, "waist", f, 0, turn(twist * .5f, lean * .5f, bank * .7f));
            key(tracks, "chest", f, 0, turn(twist, lean, bank));
            key(tracks, "head", f, 0, turn(twist * .2f, lean * .4f, bank * .8f));
            for (int i = 0; i < 2; i++) {
                String side = i == 0 ? "_r" : "_l";
                int sign = i == 0 ? 1 : -1;
                int j = 5 + i * 3;
                key(tracks, "arm" + side, f, 0, turn(twist, p[j], bank + p[j + 1] * sign));
                key(tracks, "elbow" + side, f, 0, turn(0, -p[j + 2], 0));
                int k = 11 + i * 2;
                key(tracks, "leg" + side, f, 0, turn(0, p[k], sign * p[15] + bank * .3f));
                key(tracks, "knee" + side, f, 0, turn(0, p[k + 1], 0));
                if (p.length > 16) {
                    int h = 16 + i * 2;
                    key(tracks, "blade" + side, f, 0, turn(0, p[h], p[h + 1]));
                }
            }
        }
        return new FigureClip(new float[3], tracks, Map.of(), List.of(), Map.of(), Map.of());
    }

    private static void key(
            Map<String, List<float[]>> tracks, String name, float f, float y, Quaternionf q) {
        tracks.computeIfAbsent(name, ignored -> new ArrayList<>())
                .add(new float[] {f, 0, y, 0, q.x, q.y, q.z, q.w});
    }
}
