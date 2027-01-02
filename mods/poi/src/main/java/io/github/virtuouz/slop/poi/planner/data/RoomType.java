package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A {@code room} file.
 *
 * @param pieces the hand-built pieces for each style, or for {@link #ANY_STYLE}, the one that makes
 *     the room what it is first
 * @param needs those of the pieces without which there is no such room
 * @param count the fewest and most of this room in one place
 * @param maxDoors the most connections its spot may have; halls have more than 3
 * @param requires conditions that are never broken
 * @param prefers conditions that make a spot more or less likely
 * @param lifts names of the category's rules that don't hold for this room
 * @param joins purposes that this room adds itself to, without their files being copied
 * @param form what its walls and ceiling make of the box that it has, one of {@link #FORMS}
 * @param inside its loot, mobs and the like
 */
public record RoomType(
        Category category,
        Size size,
        Map<String, List<String>> pieces,
        List<String> needs,
        IntRange count,
        int maxDoors,
        List<Rule> requires,
        List<Rule.Preference> prefers,
        List<String> lifts,
        List<Join> joins,
        String form,
        Inside inside) {
    /** A box, and what can be cut out of one. */
    public static final List<String> FORMS =
            List.of("box", "round", "eight_sided", "cross", "nave", "cave");

    /** The key of the pieces for every style that has none of its own. */
    public static final String ANY_STYLE = "slop_poi:any";

    private static final Size DEFAULT_SIZE =
            new Size(new IntRange(3, 7), new IntRange(3, 7), new IntRange(3, 5));

    /** The same with something else in it. */
    public RoomType with(Inside other) {
        return new RoomType(
                category, size, pieces, needs, count, maxDoors, requires, prefers, lifts, joins,
                form, other);
    }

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

    public static final Codec<RoomType> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<RoomType>mapCodec(instance ->
                                    instance.group(
                                                    Fields.required(Category.CODEC, "category")
                                                            .forGetter(RoomType::category),
                                                    Fields.optional(
                                                                    Size.CODEC,
                                                                    "size",
                                                                    DEFAULT_SIZE)
                                                            .forGetter(RoomType::size),
                                                    Fields.optional(
                                                                    Codec.unboundedMap(
                                                                            Fields.ID,
                                                                            Fields.ID.listOf()),
                                                                    "pieces",
                                                                    Map.of())
                                                            .forGetter(RoomType::pieces),
                                                    Fields.optional(
                                                                    Fields.ID.listOf(),
                                                                    "needs",
                                                                    List.of())
                                                            .forGetter(RoomType::needs),
                                                    Fields.optional(
                                                                    IntRange.open(),
                                                                    "count",
                                                                    IntRange.ANY)
                                                            .forGetter(RoomType::count),
                                                    Fields.optional(
                                                                    Codec.intRange(1, 16),
                                                                    "max_doors",
                                                                    3)
                                                            .forGetter(RoomType::maxDoors),
                                                    Fields.optional(
                                                                    Rule.REQUIRES,
                                                                    "requires",
                                                                    List.of())
                                                            .forGetter(RoomType::requires),
                                                    Fields.optional(
                                                                    Rule.PREFERS,
                                                                    "prefers",
                                                                    List.of())
                                                            .forGetter(RoomType::prefers),
                                                    Fields.optional(
                                                                    Codec.STRING.listOf(),
                                                                    "lifts",
                                                                    List.of())
                                                            .forGetter(RoomType::lifts),
                                                    Fields.optional(
                                                                    Join.CODEC.listOf(),
                                                                    "joins",
                                                                    List.of())
                                                            .forGetter(RoomType::joins),
                                                    Fields.optional(
                                                                    Codec.STRING.validate(name ->
                                                                            Checks.oneOf(
                                                                                    name, FORMS,
                                                                                    "form")),
                                                                    "form",
                                                                    "box")
                                                            .forGetter(RoomType::form),
                                                    Fields.optional(
                                                                    Inside.CODEC,
                                                                    "inside",
                                                                    Inside.NOTHING)
                                                            .forGetter(RoomType::inside))
                                            .apply(instance, RoomType::new)))
                    .validate(RoomType::liftsItsOwn);

    /** Why its boss would never come: no size of the room has space for it. */
    public Optional<String> refusesItsBoss() {
        return inside.boss()
                .filter(boss ->
                        Math.min(boss.width(), boss.length())
                                        > Math.min(size.width().max(), size.length().max())
                                || Math.max(boss.width(), boss.length())
                                        > Math.max(size.width().max(), size.length().max())
                                || boss.height() > size.height().max())
                .map(boss ->
                        "boss: "
                                + boss.id()
                                + " needs "
                                + boss.width()
                                + " by "
                                + boss.length()
                                + " by "
                                + boss.height()
                                + " blocks, and the room is never that large");
    }

    private static DataResult<RoomType> liftsItsOwn(RoomType room) {
        List<String> unknown =
                room.lifts.stream()
                        .filter(name -> !room.category.defaults().containsKey(name))
                        .toList();
        return unknown.isEmpty()
                ? DataResult.success(room)
                : DataResult.error(() ->
                        "lifts: the category has no rule "
                                + String.join(", ", unknown)
                                + ", only "
                                + String.join(", ", room.category.defaults().keySet()));
    }
}
