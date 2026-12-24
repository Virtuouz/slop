package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;

/**
 * A {@code shape} file: how the spots of a room map hang together. How many there are comes from
 * the purpose.
 *
 * @param doors the most connections of a spot that isn't a hub
 * @param hubs how many spots may have more, up to {@code hubDoors}
 * @param branchFrom where a side branch may start
 * @param branchLength spots in one side branch
 * @param maxDepth the most steps from the entrance to any spot
 * @param loopKinds how often each kind of loop is chosen
 * @param locks locked doors, as many of them as fit
 * @param secrets side branches behind a hidden door, as many of them as fit
 */
public record Shape(
        int doors,
        IntRange hubs,
        int hubDoors,
        BranchFrom branchFrom,
        IntRange branchLength,
        int maxDepth,
        LoopKinds loopKinds,
        IntRange locks,
        IntRange secrets) {
    private static final IntRange NONE = new IntRange(0, 0);

    /** This shape with no spot having more than this many connections. */
    public Shape limitedTo(int most) {
        return new Shape(
                Math.min(doors, most),
                hubs,
                Math.min(hubDoors, most),
                branchFrom,
                branchLength,
                maxDepth,
                loopKinds,
                locks,
                secrets);
    }

    public enum BranchFrom {
        /** The main route, but not the goal. */
        ROUTE,
        /** Only hubs. */
        HUBS,
        /** The main route and other branches, though never a branch's end. */
        ANYWHERE;

        static final Codec<BranchFrom> CODEC =
                Codec.STRING
                        .validate(name ->
                                Checks.oneOf(
                                        name,
                                        List.of("route", "hubs", "anywhere"),
                                        "place for branches"))
                        .xmap(
                                name -> valueOf(name.toUpperCase(Locale.ROOT)),
                                from -> from.name().toLowerCase(Locale.ROOT));
    }

    /**
     * The weights of a second way that is open, a shortcut that opens from the inside and a hidden
     * way. 0 leaves a kind out.
     */
    public record LoopKinds(int open, int shortcut, int secret) {
        static final Codec<LoopKinds> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                weight("open").forGetter(LoopKinds::open),
                                                weight("shortcut").forGetter(LoopKinds::shortcut),
                                                weight("secret").forGetter(LoopKinds::secret))
                                        .apply(instance, LoopKinds::new)));

        private static MapCodec<Integer> weight(String name) {
            return Fields.optional(Codec.intRange(0, 1_000_000), name, 0);
        }
    }

    public static final Codec<Shape> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<Shape>mapCodec(instance ->
                                    instance.group(
                                                    Fields.optional(
                                                                    Codec.intRange(2, 8),
                                                                    "doors",
                                                                    3)
                                                            .forGetter(Shape::doors),
                                                    Fields.optional(
                                                                    IntRange.between(0, 8),
                                                                    "hubs",
                                                                    NONE)
                                                            .forGetter(Shape::hubs),
                                                    Fields.optional(
                                                                    Codec.intRange(2, 16),
                                                                    "hub_doors",
                                                                    5)
                                                            .forGetter(Shape::hubDoors),
                                                    Fields.optional(
                                                                    BranchFrom.CODEC,
                                                                    "branch_from",
                                                                    BranchFrom.ROUTE)
                                                            .forGetter(Shape::branchFrom),
                                                    Fields.required(
                                                                    IntRange.between(1, 32),
                                                                    "branch_length")
                                                            .forGetter(Shape::branchLength),
                                                    Fields.optional(
                                                                    Codec.intRange(1, 127),
                                                                    "max_depth",
                                                                    16)
                                                            .forGetter(Shape::maxDepth),
                                                    Fields.optional(
                                                                    LoopKinds.CODEC,
                                                                    "loop_kinds",
                                                                    new LoopKinds(1, 1, 1))
                                                            .forGetter(Shape::loopKinds),
                                                    Fields.optional(
                                                                    IntRange.between(0, 32),
                                                                    "locks",
                                                                    NONE)
                                                            .forGetter(Shape::locks),
                                                    Fields.optional(
                                                                    IntRange.between(0, 32),
                                                                    "secrets",
                                                                    NONE)
                                                            .forGetter(Shape::secrets))
                                            .apply(instance, Shape::new)))
                    .validate(shape ->
                            shape.branchFrom == BranchFrom.HUBS
                                            && (shape.hubs.max() == 0 || shape.hubDoors < 3)
                                    ? DataResult.error(
                                            () -> "branch_from: hubs, but no hub can have a branch")
                                    : DataResult.success(shape));
}
