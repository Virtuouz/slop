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

/** First orbit. Keep drawings in picture numbers so the camera and effects share the same marks. */
record Orbit(float[][] runner, float[][] knight, float[][] pole, float[][] jaws, int[][] remnants) {
    static Orbit load() {
        try (var reader =
                new InputStreamReader(
                        Objects.requireNonNull(Orbit.class.getResourceAsStream("/stage/s02.json")),
                        StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Orbit.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static float[] sample(float[][] keys, float frame) {
        int i = 0;
        while (i + 1 < keys.length && keys[i + 1][0] <= frame) i++;
        float[] a = keys[i], b = keys[Math.min(i + 1, keys.length - 1)];
        float u = a == b ? 0 : Math.max(0, (frame - a[0]) / (b[0] - a[0]));
        float[] result = a.clone();
        for (int k = 1; k < a.length; k++) result[k] += (b[k] - a[k]) * u;
        return result;
    }

    float[] remnant(int[] cue, int frame) {
        if (frame < cue[0] || frame >= cue[1]) throw new IllegalArgumentException("Inactive mark");
        return sample(runner, cue[2]);
    }

    static float rad(float angle) {
        return (float) Math.toRadians(angle);
    }

    private record Drawing(Map<String, List<float[]>> tracks, float frame) {
        void key(String name, float y, float pitch, float yaw, float roll) {
            var q = new Quaternionf().rotationYXZ(rad(yaw), rad(pitch), rad(roll));
            tracks.computeIfAbsent(name, ignored -> new ArrayList<>())
                    .add(new float[] {frame, 0, y, 0, q.x, q.y, q.z, q.w});
        }
    }

    // Pack the joint rotations once. FigureClip interpolates before solving the spine and sockets.
    static FigureClip pack(float[][] keys) {
        Map<String, List<float[]>> tracks = new HashMap<>();
        for (var p : keys) {
            var d = new Drawing(tracks, p[0]);
            d.key("hips", -p[5], 0, 0, 0);
            d.key("waist", 0, p[6] * .55f, p[7] * .5f, p[8] * .55f);
            d.key("chest", 0, p[6], p[7], p[8]);
            d.key("head", 0, p[6] * .4f + p[9], -p[7] * .4f, p[8] * .5f);
            for (int side : new int[] {-1, 1}) {
                String suffix = side < 0 ? "_r" : "_l";
                int a = side < 0 ? 10 : 13;
                d.key("arm" + suffix, 0, p[a], 0, -side * p[a + 1]);
                d.key("elbow" + suffix, 0, -p[a + 2], 0, 0);
                d.key("leg" + suffix, 0, p[a + 6], 0, -side * p[a + 7]);
                d.key("knee" + suffix, 0, p[a + 8], 0, 0);
                d.key("blade" + suffix, 0, p[22], 0, -side * p[23]);
            }
        }
        return new FigureClip(new float[3], tracks, Map.of(), List.of(), Map.of(), Map.of());
    }
}
