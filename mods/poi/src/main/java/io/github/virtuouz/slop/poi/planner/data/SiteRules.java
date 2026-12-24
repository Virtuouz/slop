package io.github.virtuouz.slop.poi.planner.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * The {@code site} of a {@code poi} file: the kind of site and the conditions that all kinds share.
 *
 * @param kind a registered kind of site
 * @param biomes ids, or tags with {@code #}; empty allows every biome
 * @param dimensions empty allows every dimension
 * @param minY lowest floor
 * @param maxY highest floor
 * @param spawnDistance fewest blocks from the world spawn
 * @param apart fewest blocks from where another place is tried
 * @param settings what only this kind reads
 */
public record SiteRules(
        String kind,
        List<String> biomes,
        List<String> dimensions,
        Optional<Integer> minY,
        Optional<Integer> maxY,
        int spawnDistance,
        int apart,
        JsonObject settings) {
    /** A kind without any conditions. */
    public static SiteRules of(String kind) {
        return new SiteRules(
                kind,
                List.of(),
                List.of(),
                Optional.empty(),
                Optional.empty(),
                0,
                0,
                new JsonObject());
    }

    private static final Codec<String> BIOME =
            Codec.STRING.comapFlatMap(
                    name -> {
                        boolean tag = name.startsWith("#");
                        return Fields.ID
                                .parse(
                                        JsonOps.INSTANCE,
                                        JsonOps.INSTANCE.createString(
                                                tag ? name.substring(1) : name))
                                .map(id -> tag ? "#" + id : id);
                    },
                    name -> name);

    private static final Codec<JsonObject> OBJECT =
            Codec.PASSTHROUGH.comapFlatMap(
                    dynamic -> {
                        JsonElement json = dynamic.convert(JsonOps.INSTANCE).getValue();
                        return json.isJsonObject()
                                ? DataResult.success(json.getAsJsonObject())
                                : DataResult.error(() -> "not an object");
                    },
                    object -> new Dynamic<>(JsonOps.INSTANCE, object));

    static final Codec<SiteRules> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Fields.ID, "kind")
                                                    .forGetter(SiteRules::kind),
                                            Fields.optional(BIOME.listOf(), "biomes", List.of())
                                                    .forGetter(SiteRules::biomes),
                                            Fields.optional(
                                                            Fields.ID.listOf(),
                                                            "dimensions",
                                                            List.of())
                                                    .forGetter(SiteRules::dimensions),
                                            Codec.INT
                                                    .optionalFieldOf("min_y")
                                                    .forGetter(SiteRules::minY),
                                            Codec.INT
                                                    .optionalFieldOf("max_y")
                                                    .forGetter(SiteRules::maxY),
                                            Fields.optional(
                                                            Codec.intRange(0, 30_000_000),
                                                            "spawn_distance",
                                                            0)
                                                    .forGetter(SiteRules::spawnDistance),
                                            Fields.optional(Codec.intRange(0, 4096), "apart", 0)
                                                    .forGetter(SiteRules::apart),
                                            Fields.optional(OBJECT, "settings", new JsonObject())
                                                    .forGetter(SiteRules::settings))
                                    .apply(instance, SiteRules::new)));
}
