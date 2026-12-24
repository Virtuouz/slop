package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A {@code purpose} file: which rooms a place needs and how its room map is shaped.
 *
 * @param shape a {@code shape} file
 * @param roomCount spots on the room map
 * @param routeLength spots on the main route, the entrance and the goal included
 * @param rules more rules for rooms in places of this purpose, on top of their own
 */
public record Purpose(
        Rooms rooms,
        String shape,
        IntRange roomCount,
        IntRange routeLength,
        IntRange branches,
        IntRange loops,
        List<Added> rules) {
    private static final IntRange NONE = new IntRange(0, 0);

    /** A room that every place of this purpose has, this many times. */
    public record Needed(String id, int count) {
        static final Codec<Needed> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "id")
                                                        .forGetter(Needed::id),
                                                Fields.optional(Codec.intRange(1, 100), "count", 1)
                                                        .forGetter(Needed::count))
                                        .apply(instance, Needed::new)));
    }

    /**
     * @param rooms ids and {@code #} tags of the rooms these rules are for
     */
    public record Added(List<String> rooms, List<Rule> requires, List<Rule.Preference> prefers) {
        static final Codec<Added> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Conditions.ROOMS, "rooms")
                                                        .forGetter(Added::rooms),
                                                Fields.optional(
                                                                Rule.REQUIRES,
                                                                "requires",
                                                                List.of())
                                                        .forGetter(Added::requires),
                                                Fields.optional(Rule.PREFERS, "prefers", List.of())
                                                        .forGetter(Added::prefers))
                                        .apply(instance, Added::new)));
    }

    public record Rooms(List<Needed> required, List<Weighted> optional, List<Weighted> rare) {
        static final Codec<Rooms> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(
                                                                Needed.CODEC.listOf(),
                                                                "required",
                                                                List.of())
                                                        .forGetter(Rooms::required),
                                                Fields.optional(
                                                                Weighted.CODEC.listOf(),
                                                                "optional",
                                                                List.of())
                                                        .forGetter(Rooms::optional),
                                                Fields.optional(
                                                                Weighted.CODEC.listOf(),
                                                                "rare",
                                                                List.of())
                                                        .forGetter(Rooms::rare))
                                        .apply(instance, Rooms::new)));
    }

    public static final Codec<Purpose> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Rooms.CODEC, "rooms")
                                                    .forGetter(Purpose::rooms),
                                            Fields.required(Fields.ID, "shape")
                                                    .forGetter(Purpose::shape),
                                            Fields.required(IntRange.between(2, 128), "room_count")
                                                    .forGetter(Purpose::roomCount),
                                            Fields.required(
                                                            IntRange.between(2, 128),
                                                            "route_length")
                                                    .forGetter(Purpose::routeLength),
                                            Fields.optional(
                                                            IntRange.between(0, 127),
                                                            "branches",
                                                            NONE)
                                                    .forGetter(Purpose::branches),
                                            Fields.optional(IntRange.between(0, 32), "loops", NONE)
                                                    .forGetter(Purpose::loops),
                                            Fields.optional(
                                                            Added.CODEC.listOf(),
                                                            "rules",
                                                            List.of())
                                                    .forGetter(Purpose::rules))
                                    .apply(instance, Purpose::new)));
}
