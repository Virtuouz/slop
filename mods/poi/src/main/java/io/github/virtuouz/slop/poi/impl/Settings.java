package io.github.virtuouz.slop.poi.impl;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.Fields;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code config/slop_poi.json}. The mod stands alone, so it doesn't use the core's config files.
 *
 * @param enabled whether places are generated at all
 * @param distance the average distance between places, in chunks
 * @param sceneDistance the same for scenes: small things without rooms, which are met often
 * @param landmarkDistance the same for landmarks: large and rare
 * @param leftOut ids of {@code poi} files that are never built
 */
public record Settings(
        boolean enabled,
        int distance,
        int sceneDistance,
        int landmarkDistance,
        List<String> leftOut) {
    /** How often something comes. Each has its own distance. */
    public enum Tier {
        SCENE,
        PLACE,
        LANDMARK;

        public static final Codec<Tier> CODEC =
                Codec.STRING.comapFlatMap(
                        name -> {
                            for (Tier tier : values()) {
                                if (tier.id().equals(name)) {
                                    return DataResult.success(tier);
                                }
                            }
                            return DataResult.error(() -> "no tier of places: " + name);
                        },
                        Tier::id);

        private String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Settings DEFAULTS = new Settings(true, 24, 12, 72, List.of());

    private static final Logger LOGGER = LoggerFactory.getLogger("slop_poi");

    private static final Codec<Settings> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.BOOL
                                            .optionalFieldOf("enabled", DEFAULTS.enabled)
                                            .forGetter(Settings::enabled),
                                    Codec.intRange(2, 4096)
                                            .optionalFieldOf("distance", DEFAULTS.distance)
                                            .forGetter(Settings::distance),
                                    Codec.intRange(2, 4096)
                                            .optionalFieldOf(
                                                    "scene_distance", DEFAULTS.sceneDistance)
                                            .forGetter(Settings::sceneDistance),
                                    Codec.intRange(2, 4096)
                                            .optionalFieldOf(
                                                    "landmark_distance", DEFAULTS.landmarkDistance)
                                            .forGetter(Settings::landmarkDistance),
                                    Fields.ID
                                            .listOf()
                                            .optionalFieldOf("left_out", DEFAULTS.leftOut)
                                            .forGetter(Settings::leftOut))
                            .apply(instance, Settings::new));

    public Settings(boolean enabled, int distance, List<String> leftOut) {
        this(enabled, distance, DEFAULTS.sceneDistance, DEFAULTS.landmarkDistance, leftOut);
    }

    /** The average distance between two of a tier, in chunks. */
    public int distance(Tier tier) {
        return switch (tier) {
            case SCENE -> sceneDistance;
            case PLACE -> distance;
            case LANDMARK -> landmarkDistance;
        };
    }

    public boolean allows(String poi) {
        return enabled && !leftOut.contains(poi);
    }

    /**
     * Reads the file, and writes it with every setting if it is missing or incomplete. A file that
     * can't be read is left alone and the defaults are used.
     */
    public static Settings load(Path path) {
        try {
            JsonElement found =
                    Files.exists(path) ? JsonParser.parseString(Files.readString(path)) : null;
            Settings settings =
                    found == null
                            ? DEFAULTS
                            : CODEC.parse(JsonOps.INSTANCE, found)
                                    .getOrThrow(JsonParseException::new);
            // The codec leaves out settings at their default, but the file shows every one.
            JsonObject all = new JsonObject();
            all.addProperty("enabled", settings.enabled);
            all.addProperty("distance", settings.distance);
            all.addProperty("scene_distance", settings.sceneDistance);
            all.addProperty("landmark_distance", settings.landmarkDistance);
            all.add(
                    "left_out",
                    Fields.ID
                            .listOf()
                            .encodeStart(JsonOps.INSTANCE, settings.leftOut)
                            .getOrThrow(JsonParseException::new));
            if (found == null || !found.getAsJsonObject().keySet().containsAll(all.keySet())) {
                Files.createDirectories(path.getParent());
                Files.writeString(
                        path, new GsonBuilder().setPrettyPrinting().create().toJson(all) + "\n");
            }
            return settings;
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Could not read or write {}, using the defaults", path, e);
            return DEFAULTS;
        }
    }
}
