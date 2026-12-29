package io.github.virtuouz.slop.bosses.celophane;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3f;

/** Only the paths from the root to the two palms, from the same files the player draws. */
final class HandRig {
    private static final Map<String, HandRig> MODELS = new ConcurrentHashMap<>();

    static HandRig of(String model) {
        return MODELS.computeIfAbsent(model, HandRig::new);
    }

    record Key(double at, Vector3f value) {}

    record Motion(Key[] rotation, Key[] position, Key[] scale) {
        static final Motion STILL = new Motion(new Key[0], new Key[0], new Key[0]);
    }

    record Clip(double ticks, Map<String, Motion> bones) {
        Motion motion(String bone) {
            return bones.getOrDefault(bone, Motion.STILL);
        }
    }

    record Bone(String name, String parent, Vector3f pivot, Vector3f rest) {}

    final Map<String, Bone> bones = new LinkedHashMap<>();
    final Map<String, Clip> clips = new HashMap<>();
    final Map<String, Vector3f> marks = new HashMap<>();

    private HandRig(String model) {
        Map<String, JsonObject> geometry = new HashMap<>();
        read("geo/entity/" + model + ".geo.json")
                .getAsJsonArray("minecraft:geometry")
                .get(0)
                .getAsJsonObject()
                .getAsJsonArray("bones")
                .forEach(element -> {
                    JsonObject bone = element.getAsJsonObject();
                    geometry.put(bone.get("name").getAsString(), bone);
                });
        for (String side : DoomHands.SIDES) {
            String hand = "hand_" + side;
            add(geometry, hand + "_skin");
            String aim = "aim_" + side;
            marks.put(aim, pivot(geometry.get(aim + "_at")).sub(bones.get(aim).pivot));
            // The wide palm below the wrist.
            JsonObject palm =
                    geometry.get(hand + "_skin").getAsJsonArray("cubes").get(1).getAsJsonObject();
            marks.put(
                    hand,
                    flip(
                            vector(palm.getAsJsonArray("origin"))
                                    .add(vector(palm.getAsJsonArray("size")).mul(0.5F))));
        }
        read("animations/entity/" + model + ".animation.json")
                .getAsJsonObject("animations")
                .entrySet()
                .forEach(entry -> {
                    JsonObject clip = entry.getValue().getAsJsonObject();
                    JsonObject moves = clip.getAsJsonObject("bones");
                    Map<String, Motion> motion = new HashMap<>();
                    for (String name : bones.keySet()) {
                        if (moves.has(name)) {
                            JsonObject move = moves.getAsJsonObject(name);
                            motion.put(
                                    name,
                                    new Motion(
                                            keys(move, "rotation"),
                                            keys(move, "position"),
                                            keys(move, "scale")));
                        }
                    }
                    clips.put(
                            entry.getKey(),
                            new Clip(clip.get("animation_length").getAsDouble() * 20, motion));
                });
    }

    private void add(Map<String, JsonObject> geometry, String name) {
        if (bones.containsKey(name)) {
            return;
        }
        JsonObject bone = geometry.get(name);
        String parent = bone.has("parent") ? bone.get("parent").getAsString() : "";
        if (!parent.isEmpty()) {
            add(geometry, parent);
        }
        Vector3f rest =
                bone.has("rotation") ? vector(bone.getAsJsonArray("rotation")) : new Vector3f();
        bones.put(name, new Bone(name, parent, pivot(bone), rest));
    }

    private static Vector3f pivot(JsonObject bone) {
        return flip(vector(bone.getAsJsonArray("pivot")));
    }

    private static Vector3f flip(Vector3f point) {
        point.x = -point.x;
        return point;
    }

    private static Key[] keys(JsonObject move, String channel) {
        if (!move.has(channel)) {
            return new Key[0];
        }
        return move.getAsJsonObject(channel).entrySet().stream()
                .map(entry ->
                        new Key(
                                Double.parseDouble(entry.getKey()) * 20,
                                vector(
                                        entry.getValue()
                                                .getAsJsonObject()
                                                .getAsJsonArray("vector"))))
                .toArray(Key[]::new);
    }

    private static Vector3f vector(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static JsonObject read(String path) {
        try (var in =
                new InputStreamReader(
                        HandRig.class.getResourceAsStream("/assets/slop_bosses/" + path),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
