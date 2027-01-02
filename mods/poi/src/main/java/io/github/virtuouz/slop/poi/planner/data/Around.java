package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * What lies around a single building on the land: the {@code around} of a style's {@code outside}.
 * Everything in it follows the land as it is, block by block, except for things that are built
 * level, for which the land is shaped.
 */
public record Around(Optional<Road> road, Optional<Fence> fence, List<Thing> things) {
    private static final List<String> SIDES = List.of("front", "left", "right", "back");

    /**
     * A road past the front, which the path from the door leads to. It fades out at both ends.
     *
     * @param out free blocks between the house and the road
     * @param length how far it goes to each side of the door
     * @param worn the share of its blocks that the grass has taken back
     */
    public record Road(int out, int width, int length, double worn, List<Weighted> blocks) {
        static final Codec<Road> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Codec.intRange(3, 14), "out", 7)
                                                        .forGetter(Road::out),
                                                Fields.optional(Codec.intRange(2, 7), "width", 3)
                                                        .forGetter(Road::width),
                                                Fields.optional(Codec.intRange(6, 30), "length", 22)
                                                        .forGetter(Road::length),
                                                Fields.optional(
                                                                Codec.doubleRange(0, 1),
                                                                "worn",
                                                                0.15)
                                                        .forGetter(Road::worn),
                                                Fields.required(Checks.choices(), "blocks")
                                                        .forGetter(Road::blocks))
                                        .apply(instance, Road::new)));
    }

    /**
     * A fence, wall or hedge, open where the path and the road go through.
     *
     * @param out free blocks between it and the house
     * @param column block states from the ground up
     * @param post the same for a post; none if empty
     * @param every a post after so many blocks
     * @param gaps the share of the columns that are gone
     */
    public record Fence(
            int out,
            List<String> column,
            List<String> post,
            int every,
            double gaps,
            List<String> sides) {
        static final Codec<Fence> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Codec.intRange(3, 14), "out", 4)
                                                        .forGetter(Fence::out),
                                                Fields.required(Codec.STRING.listOf(1, 8), "column")
                                                        .forGetter(Fence::column),
                                                Fields.optional(
                                                                Codec.STRING.listOf(),
                                                                "post",
                                                                List.of())
                                                        .forGetter(Fence::post),
                                                Fields.optional(Codec.intRange(2, 32), "every", 6)
                                                        .forGetter(Fence::every),
                                                Fields.optional(
                                                                Codec.doubleRange(0, 1),
                                                                "gaps",
                                                                0.0)
                                                        .forGetter(Fence::gaps),
                                                Fields.optional(
                                                                Codec.STRING
                                                                        .validate(side ->
                                                                                Checks.oneOf(
                                                                                        side, SIDES,
                                                                                        "side"))
                                                                        .listOf(),
                                                                "sides",
                                                                SIDES)
                                                        .forGetter(Fence::sides))
                                        .apply(instance, Fence::new)));
    }

    /**
     * A piece of the kind {@code outside}, drawn with its front to the south. Of its structures one
     * is chosen.
     *
     * @param from the side of the house it stands at, or {@code road}; or {@code over} for what
     *     stands over the stair down to a place below the ground. That one leaves its middle free,
     *     five by five blocks, and a way out to its front
     * @param out free blocks between that side and the piece; on a road, from its middle to the
     *     middle of the piece, away from the house
     * @param along from the door, or from the middle of another side, to the middle of the piece;
     *     more is to the right as one looks at that side
     * @param chance how many places have it
     * @param turn clockwise quarters, counted from looking away from the house
     * @param sink how many of its lowest layers lie in the ground, such as the soil of a bed
     * @param drape whether each of its columns stands on the land as it is, instead of all of it on
     *     one level
     */
    public record Thing(
            String piece,
            String from,
            IntRange out,
            IntRange along,
            double chance,
            int turn,
            int sink,
            boolean drape) {
        static final Codec<Thing> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "piece")
                                                        .forGetter(Thing::piece),
                                                Fields.optional(
                                                                Codec.STRING.validate(side ->
                                                                        Checks.oneOf(
                                                                                side,
                                                                                List.of(
                                                                                        "front",
                                                                                        "left",
                                                                                        "right",
                                                                                        "back",
                                                                                        "road",
                                                                                        "over"),
                                                                                "side")),
                                                                "from",
                                                                "front")
                                                        .forGetter(Thing::from),
                                                Fields.optional(
                                                                IntRange.between(-24, 24),
                                                                "out",
                                                                new IntRange(3, 6))
                                                        .forGetter(Thing::out),
                                                Fields.optional(
                                                                IntRange.between(-30, 30),
                                                                "along",
                                                                new IntRange(-10, 10))
                                                        .forGetter(Thing::along),
                                                Fields.optional(
                                                                Codec.doubleRange(0, 1),
                                                                "chance",
                                                                1.0)
                                                        .forGetter(Thing::chance),
                                                Fields.optional(Codec.intRange(0, 3), "turn", 0)
                                                        .forGetter(Thing::turn),
                                                Fields.optional(Codec.intRange(0, 8), "sink", 0)
                                                        .forGetter(Thing::sink),
                                                Fields.optional(Codec.BOOL, "drape", false)
                                                        .forGetter(Thing::drape))
                                        .apply(instance, Thing::new)));
    }

    static final Codec<Around> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Road.CODEC
                                                    .optionalFieldOf("road")
                                                    .forGetter(Around::road),
                                            Fence.CODEC
                                                    .optionalFieldOf("fence")
                                                    .forGetter(Around::fence),
                                            Fields.optional(
                                                            Thing.CODEC.listOf(),
                                                            "things",
                                                            List.of())
                                                    .forGetter(Around::things))
                                    .apply(instance, Around::new)));
}
