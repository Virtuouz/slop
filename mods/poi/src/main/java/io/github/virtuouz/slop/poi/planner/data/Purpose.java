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
 */
public record Purpose(
        Rooms rooms,
        String shape,
        IntRange roomCount,
        IntRange routeLength,
        IntRange branches,
        IntRange loops) {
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
                                                    .forGetter(Purpose::loops))
                                    .apply(instance, Purpose::new)));
}
