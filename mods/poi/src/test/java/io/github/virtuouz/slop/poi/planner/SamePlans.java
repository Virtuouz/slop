package io.github.virtuouz.slop.poi.planner;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;

/** One number for many plans, to see whether any of them changed. */
public final class SamePlans {
    private SamePlans() {}

    /** The sample places on flat and on sloping ground, on roomy and narrow sites. */
    public static String samples() {
        List<String> lines = new ArrayList<>();
        for (String name : Samples.names()) {
            Recipe recipe = Samples.recipe(name);
            for (long seed = 1; seed <= 60; seed++) {
                Site flat = Review.site(recipe, seed, Integer.MAX_VALUE);
                lines.add(line(recipe, flat, seed));
                int width = 25 + (int) seed % 3 * 11;
                List<Integer> slope = new ArrayList<>();
                for (int i = 0; i < width * 31; i++) {
                    slope.add(i % width / 9);
                }
                Facing front = Facing.values()[(int) seed % 4];
                lines.add(line(recipe, new Site(flat.kind(), width, 31, 30, front, slope), seed));
            }
        }
        return hash(lines);
    }

    private static String line(Recipe recipe, Site site, long seed) {
        Planner.Result result = Planner.standard().plan(recipe, site, seed);
        return result.plan().map(SamePlans::written).orElse(result.reason());
    }

    /** As it is saved, with the fields in the order of their names: a new one may move the rest. */
    public static String written(Plan plan) {
        return sorted(Plan.CODEC.encodeStart(JsonOps.INSTANCE, plan).getOrThrow()).toString();
    }

    private static JsonElement sorted(JsonElement json) {
        if (json.isJsonArray()) {
            JsonArray array = new JsonArray();
            json.getAsJsonArray().forEach(element -> array.add(sorted(element)));
            return array;
        }
        if (!json.isJsonObject()) {
            return json;
        }
        JsonObject object = new JsonObject();
        new TreeMap<>(json.getAsJsonObject().asMap())
                .forEach((name, value) -> object.add(name, sorted(value)));
        return object;
    }

    public static String hash(List<String> lines) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            lines.forEach(line -> digest.update((line + "\n").getBytes(StandardCharsets.UTF_8)));
            return HexFormat.of().formatHex(digest.digest(), 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
