package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the little of glTF that the compiler needs: animations of nodes without parents, with one
 * buffer inside the file and linear keys. mods/combat/art/README.md says how to export that.
 */
final class Gltf {
    private static final String PREFIX = "data:application/octet-stream;base64,";
    private static final int MOST_BYTES = 4 * 1024 * 1024;
    private static final int MOST_KEYS = 65536;
    private static final float TICKS = 20;

    /**
     * The moving nodes of an animation by name. A node that only turns has its place at 0, 0, 0.
     */
    record Animation(String name, Map<String, List<Track.Key>> nodes) {}

    private final JsonObject file;
    private final ByteBuffer data;

    private Gltf(JsonObject file) {
        this.file = file;
        require(
                file.getAsJsonObject("asset").get("version").getAsString().equals("2.0"),
                "expected glTF 2.0");
        require(file.getAsJsonArray("buffers").size() == 1, "expected one buffer");
        JsonObject buffer = entry("buffers", 0);
        require(
                buffer.has("uri") && buffer.get("uri").getAsString().startsWith(PREFIX),
                "the buffer must be inside the file");
        data =
                ByteBuffer.wrap(
                                Base64.getDecoder()
                                        .decode(
                                                buffer.get("uri")
                                                        .getAsString()
                                                        .substring(PREFIX.length())))
                        .order(ByteOrder.LITTLE_ENDIAN);
        require(data.limit() == buffer.get("byteLength").getAsInt(), "wrong buffer length");
    }

    /**
     * @throws IllegalArgumentException with the reason if the file can't be used
     */
    static List<Animation> read(byte[] bytes) {
        require(bytes.length <= MOST_BYTES, "more than 4 MiB");
        try {
            JsonObject file =
                    JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            for (String part :
                    List.of("buffers", "nodes", "accessors", "bufferViews", "animations")) {
                require(file.has(part), "has no " + part);
            }
            require(file.has("asset"), "has no asset");
            Gltf gltf = new Gltf(file);
            for (JsonElement node : file.getAsJsonArray("nodes")) {
                require(!node.getAsJsonObject().has("children"), "nodes must have no children");
            }
            List<Animation> animations = new ArrayList<>();
            for (JsonElement animation : file.getAsJsonArray("animations")) {
                animations.add(gltf.animation(animation.getAsJsonObject()));
            }
            return animations;
        } catch (JsonParseException
                | IllegalStateException
                | IndexOutOfBoundsException
                | NullPointerException
                | ClassCastException e) {
            throw new IllegalArgumentException("broken glTF: " + e.getMessage(), e);
        }
    }

    private Animation animation(JsonObject animation) {
        Map<String, float[][]> places = new LinkedHashMap<>();
        Map<String, float[][]> turns = new LinkedHashMap<>();
        Map<Integer, float[]> clocks = new HashMap<>();
        JsonArray samplers = animation.getAsJsonArray("samplers");
        for (JsonElement element : animation.getAsJsonArray("channels")) {
            JsonObject channel = element.getAsJsonObject();
            JsonObject target = channel.getAsJsonObject("target");
            String name = entry("nodes", target.get("node").getAsInt()).get("name").getAsString();
            String path = target.get("path").getAsString();
            boolean place = path.equals("translation");
            require(place || path.equals("rotation"), "unexpected " + path + " on " + name);
            JsonObject sampler = samplers.get(channel.get("sampler").getAsInt()).getAsJsonObject();
            require(
                    !sampler.has("interpolation")
                            || sampler.get("interpolation").getAsString().equals("LINEAR"),
                    name + " needs linear keys");
            float[] times = clocks.computeIfAbsent(sampler.get("input").getAsInt(), this::times);
            float[] values = floats(sampler.get("output").getAsInt(), place ? 3 : 4);
            require(
                    values.length == (place ? 3 : 4) * times.length,
                    "wrong number of keys on " + name);
            require(
                    (place ? places : turns).put(name, new float[][] {times, values}) == null,
                    "two " + path + " tracks on " + name);
        }
        Map<String, List<Track.Key>> nodes = new LinkedHashMap<>();
        turns.forEach((name, turn) -> {
            float[][] place = places.remove(name);
            // Both on one clock: one key is one moment.
            require(
                    place == null || place[0] == turn[0],
                    name + " needs its place and its turn at the same times");
            nodes.put(name, keys(turn[0], place == null ? null : place[1], turn[1], name));
        });
        require(places.isEmpty(), "only moves and never turns: " + places.keySet());
        return new Animation(
                animation.has("name") ? animation.get("name").getAsString() : "", nodes);
    }

    private static List<Track.Key> keys(float[] times, float[] place, float[] turn, String name) {
        List<Track.Key> keys = new ArrayList<>();
        for (int i = 0; i < times.length; i++) {
            float norm = 0;
            for (int j = 0; j < 4; j++) {
                norm += turn[i * 4 + j] * turn[i * 4 + j];
            }
            require(Math.abs(norm - 1) < 0.001, "a turn of " + name + " has not length 1");
            keys.add(
                    new Track.Key(
                            times[i] * TICKS,
                            place == null ? 0 : place[i * 3],
                            place == null ? 0 : place[i * 3 + 1],
                            place == null ? 0 : place[i * 3 + 2],
                            turn[i * 4],
                            turn[i * 4 + 1],
                            turn[i * 4 + 2],
                            turn[i * 4 + 3]));
        }
        return keys;
    }

    private float[] times(int accessor) {
        float[] times = floats(accessor, 1);
        require(times[0] == 0, "must begin at 0 seconds");
        for (int i = 1; i < times.length; i++) {
            require(times[i] > times[i - 1], "key times must rise");
        }
        return times;
    }

    private float[] floats(int index, int size) {
        JsonObject accessor = entry("accessors", index);
        String type = size == 1 ? "SCALAR" : "VEC" + size;
        require(
                !accessor.has("sparse")
                        && accessor.get("componentType").getAsInt() == 5126
                        && type.equals(accessor.get("type").getAsString()),
                "expected floats as " + type);
        JsonObject view = entry("bufferViews", accessor.get("bufferView").getAsInt());
        require(
                view.get("buffer").getAsInt() == 0 && !view.has("byteStride"),
                "expected keys without gaps");
        int count = accessor.get("count").getAsInt();
        int offset = offset(accessor);
        int length = view.get("byteLength").getAsInt();
        require(
                count > 1
                        && count <= MOST_KEYS
                        && offset >= 0
                        && offset + 4L * size * count <= length
                        && offset(view) >= 0
                        && (long) offset(view) + length <= data.limit(),
                "keys outside the buffer");
        float[] values = new float[size * count];
        data.slice(offset(view), length)
                .order(ByteOrder.LITTLE_ENDIAN)
                .position(offset)
                .asFloatBuffer()
                .get(values);
        for (float value : values) {
            require(Float.isFinite(value), "a key isn't a number");
        }
        return values;
    }

    private static int offset(JsonObject object) {
        return object.has("byteOffset") ? object.get("byteOffset").getAsInt() : 0;
    }

    private JsonObject entry(String array, int index) {
        return file.getAsJsonArray(array).get(index).getAsJsonObject();
    }

    static void require(boolean valid, String reason) {
        if (!valid) {
            throw new IllegalArgumentException(reason);
        }
    }
}
