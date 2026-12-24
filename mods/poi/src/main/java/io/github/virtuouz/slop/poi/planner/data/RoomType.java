package io.github.virtuouz.slop.poi.planner.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;

/**
 * A {@code room} file.
 *
 * <p>The conditions of the placement rules are kept as they are written. Their names and values are
 * the placement step's to read, which doesn't exist yet.
 *
 * @param pieces the hand-built pieces for each style
 * @param count the fewest and most of this room in one place
 * @param requires conditions that are never broken
 * @param prefers conditions that make a spot more or less likely
 * @param joins purposes that this room adds itself to, without their files being copied
 */
public record RoomType(
        Category category,
        Size size,
        Map<String, List<String>> pieces,
        IntRange count,
        List<JsonObject> requires,
        List<Preference> prefers,
        List<Join> joins) {
    private static final Size DEFAULT_SIZE =
            new Size(new IntRange(3, 7), new IntRange(3, 7), new IntRange(3, 5));

    /** A condition and how much it counts. */
    public record Preference(JsonObject condition, double weight) {}

    public enum Group {
        REQUIRED,
        OPTIONAL,
        RARE;

        static final Codec<Group> CODEC =
                Codec.STRING
                        .validate(name ->
                                Checks.oneOf(
                                        name, List.of("required", "optional", "rare"), "group"))
                        .xmap(
                                name -> valueOf(name.toUpperCase(java.util.Locale.ROOT)),
                                group -> group.name().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * @param weight for optional and rare rooms
     * @param count for required rooms
     */
    public record Join(String purpose, Group group, int weight, int count) {
        static final Codec<Join> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "purpose")
                                                        .forGetter(Join::purpose),
                                                Fields.optional(Group.CODEC, "as", Group.OPTIONAL)
                                                        .forGetter(Join::group),
                                                Fields.optional(
                                                                Codec.intRange(1, 1_000_000),
                                                                "weight",
                                                                1)
                                                        .forGetter(Join::weight),
                                                Fields.optional(Codec.intRange(1, 100), "count", 1)
                                                        .forGetter(Join::count))
                                        .apply(instance, Join::new)));
    }

    private static final Codec<JsonObject> OBJECT =
            Codec.PASSTHROUGH.comapFlatMap(
                    dynamic -> {
                        JsonElement json = dynamic.convert(JsonOps.INSTANCE).getValue();
                        return json.isJsonObject()
                                ? DataResult.success(json.getAsJsonObject())
                                : DataResult.error(() -> "not an object: " + json);
                    },
                    json -> new Dynamic<>(JsonOps.INSTANCE, json));

    private static final Codec<JsonObject> CONDITION =
            OBJECT.validate(json ->
                    json.isEmpty()
                            ? DataResult.error(() -> "a rule without a condition")
                            : DataResult.success(json));

    private static final Codec<Preference> PREFERENCE =
            OBJECT.comapFlatMap(
                    RoomType::preference,
                    preference -> {
                        JsonObject json = preference.condition().deepCopy();
                        json.addProperty("weight", preference.weight());
                        return json;
                    });

    private static DataResult<Preference> preference(JsonObject json) {
        JsonElement weight = json.get("weight");
        if (weight == null
                || !weight.isJsonPrimitive()
                || !weight.getAsJsonPrimitive().isNumber()
                || !(weight.getAsDouble() > 0)) {
            return DataResult.error(() -> "weight: a preference needs a number above 0");
        }
        JsonObject condition = json.deepCopy();
        condition.remove("weight");
        return condition.isEmpty()
                ? DataResult.error(() -> "a rule without a condition")
                : DataResult.success(new Preference(condition, weight.getAsDouble()));
    }

    public static final Codec<RoomType> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Category.CODEC, "category")
                                                    .forGetter(RoomType::category),
                                            Fields.optional(Size.CODEC, "size", DEFAULT_SIZE)
                                                    .forGetter(RoomType::size),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Fields.ID, Fields.ID.listOf()),
                                                            "pieces",
                                                            Map.of())
                                                    .forGetter(RoomType::pieces),
                                            Fields.optional(IntRange.open(), "count", IntRange.ANY)
                                                    .forGetter(RoomType::count),
                                            Fields.optional(
                                                            CONDITION.listOf(),
                                                            "requires",
                                                            List.of())
                                                    .forGetter(RoomType::requires),
                                            Fields.optional(
                                                            PREFERENCE.listOf(),
                                                            "prefers",
                                                            List.of())
                                                    .forGetter(RoomType::prefers),
                                            Fields.optional(Join.CODEC.listOf(), "joins", List.of())
                                                    .forGetter(RoomType::joins))
                                    .apply(instance, RoomType::new)));
}
