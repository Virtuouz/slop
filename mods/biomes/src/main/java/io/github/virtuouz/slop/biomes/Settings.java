package io.github.virtuouz.slop.biomes;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.biomes.data.Fields;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code config/slop_biomes.json}. The mod stands alone, so it doesn't use the core's config files.
 * All of them only decide what new land gets: a biome that is switched off stays known to the game,
 * so land that has it keeps it.
 *
 * @param enabled whether new land gets biomes of ours at all
 * @param common how common they are, as a factor on what each file says
 * @param leftOut ids of biomes that new land never gets
 * @param limits for every dimension
 * @param dimensions limits of single dimensions by id, instead of those for all
 */
public record Settings(
        boolean enabled,
        double common,
        List<String> leftOut,
        Limits limits,
        Map<String, Limits> dimensions) {
    /**
     * How much of the land may be ours at most, however many biomes there are. From 0 to 1.
     *
     * @param atMost all of them together, of each kind of land
     * @param rareAtMost the part of it that is kept for rare ones
     */
    public record Limits(double atMost, double rareAtMost) {
        private static final MapCodec<Limits> CODEC =
                RecordCodecBuilder.mapCodec(instance ->
                        instance.group(
                                        Codec.doubleRange(0, 1)
                                                .optionalFieldOf("at_most", 0.4)
                                                .forGetter(Limits::atMost),
                                        Codec.doubleRange(0, 1)
                                                .optionalFieldOf("rare_at_most", 0.05)
                                                .forGetter(Limits::rareAtMost))
                                .apply(instance, Limits::new));
    }

    public static final Settings DEFAULTS =
            new Settings(true, 1, List.of(), new Limits(0.4, 0.05), Map.of());

    private static final double MOST_COMMON = 10;

    private static final Logger LOGGER = LoggerFactory.getLogger("slop_biomes");

    private static final Codec<Settings> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.BOOL
                                            .optionalFieldOf("enabled", DEFAULTS.enabled)
                                            .forGetter(Settings::enabled),
                                    Codec.doubleRange(0, MOST_COMMON)
                                            .optionalFieldOf("common", DEFAULTS.common)
                                            .forGetter(Settings::common),
                                    Fields.ID
                                            .listOf()
                                            .optionalFieldOf("left_out", DEFAULTS.leftOut)
                                            .forGetter(Settings::leftOut),
                                    Limits.CODEC.forGetter(Settings::limits),
                                    Codec.unboundedMap(Fields.ID, Limits.CODEC.codec())
                                            .optionalFieldOf("dimensions", DEFAULTS.dimensions)
                                            .forGetter(Settings::dimensions))
                            .apply(instance, Settings::new));

    public boolean allows(String biome) {
        return enabled && common > 0 && !leftOut.contains(biome);
    }

    public Limits limits(String dimension) {
        return dimensions.getOrDefault(dimension, limits);
    }

    /** Every setting, also those at their default, which the codec would leave out. */
    public JsonObject toJson() {
        JsonObject all = new JsonObject();
        all.addProperty("enabled", enabled);
        all.addProperty("common", common);
        all.add(
                "left_out",
                Fields.ID
                        .listOf()
                        .encodeStart(JsonOps.INSTANCE, leftOut)
                        .getOrThrow(JsonParseException::new));
        write(limits, all);
        JsonObject single = new JsonObject();
        new TreeMap<>(dimensions)
                .forEach((id, limits) -> single.add(id, write(limits, new JsonObject())));
        all.add("dimensions", single);
        return all;
    }

    private static JsonObject write(Limits limits, JsonObject to) {
        to.addProperty("at_most", limits.atMost);
        to.addProperty("rare_at_most", limits.rareAtMost);
        return to;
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
            JsonObject all = settings.toJson();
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
