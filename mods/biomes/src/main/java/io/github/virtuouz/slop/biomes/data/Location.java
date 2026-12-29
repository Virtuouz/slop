package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Where a biome is, for each dimension it is in.
 *
 * @param dimensions by the dimension's id
 */
public record Location(Map<String, Spot> dimensions) {
    /** About how many blocks an area is across, before the game's own borders cut it. */
    public enum Size {
        SMALL(256),
        MEDIUM(512),
        LARGE(1024);

        public final int blocks;

        Size(int blocks) {
            this.blocks = blocks;
        }

        private static final Codec<Size> CODEC =
                Codec.STRING.comapFlatMap(Size::read, size -> size.name().toLowerCase(Locale.ROOT));

        private static DataResult<Size> read(String name) {
            for (Size size : values()) {
                if (size.name().toLowerCase(Locale.ROOT).equals(name)) {
                    return DataResult.success(size);
                }
            }
            return DataResult.error(() -> "not small, medium or large: " + name);
        }
    }

    public record Range(double min, double max) {
        public static final Range ANY = new Range(-Double.MAX_VALUE, Double.MAX_VALUE);

        private static final Codec<Range> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Range>mapCodec(instance ->
                                        instance.group(
                                                        Fields.optional(
                                                                        Codec.DOUBLE,
                                                                        "min",
                                                                        ANY.min)
                                                                .forGetter(Range::min),
                                                        Fields.optional(
                                                                        Codec.DOUBLE,
                                                                        "max",
                                                                        ANY.max)
                                                                .forGetter(Range::max))
                                                .apply(instance, Range::new)))
                        .validate(range ->
                                range.min <= range.max
                                        ? DataResult.success(range)
                                        : DataResult.error(() -> "min is above max"));

        public boolean has(double value) {
            return value >= min && value <= max;
        }
    }

    /**
     * @param insteadOf biomes or tags of biomes, true for those it may take the place of and false
     *     for exceptions
     * @param share for an ordinary biome: how much of the land that it may replace, 0 to 1
     * @param shares overrides for individual biome ids named in instead_of
     * @param every for a rare biome: one area in each square of so many blocks
     * @param fromMiddle distance of an area's middle from the middle of the world, in blocks
     * @param temperature as the game's noise has it, about -1 to 1
     * @param moisture like temperature
     * @param height between which heights the biome is there. Elsewhere the game's stays.
     */
    public record Spot(
            Map<String, Boolean> insteadOf,
            Optional<Double> share,
            Map<String, Double> shares,
            Optional<Integer> every,
            Size size,
            Range fromMiddle,
            Range temperature,
            Range moisture,
            Range height) {
        private static final int CLOSEST = 1000;
        private static final int FARTHEST = 100_000;

        private static final Codec<String> ID_OR_TAG =
                Codec.STRING.validate(text ->
                        Fields.ID
                                .parse(
                                        JsonOps.INSTANCE,
                                        new JsonPrimitive(
                                                text.startsWith("#") ? text.substring(1) : text))
                                .map(id -> text));

        private static final Codec<Spot> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Spot>mapCodec(instance ->
                                        instance.group(
                                                        Fields.optional(
                                                                        Codec.unboundedMap(
                                                                                ID_OR_TAG,
                                                                                Codec.BOOL),
                                                                        "instead_of",
                                                                        Map.of())
                                                                .forGetter(Spot::insteadOf),
                                                        Fields.optional(
                                                                        Codec.doubleRange(0, 1),
                                                                        "share")
                                                                .forGetter(Spot::share),
                                                        Fields.optional(
                                                                        Codec.unboundedMap(
                                                                                Fields.ID,
                                                                                Codec.doubleRange(
                                                                                        0, 1)),
                                                                        "shares",
                                                                        Map.of())
                                                                .forGetter(Spot::shares),
                                                        Fields.optional(
                                                                        Codec.intRange(
                                                                                CLOSEST, FARTHEST),
                                                                        "every")
                                                                .forGetter(Spot::every),
                                                        Fields.optional(
                                                                        Size.CODEC,
                                                                        "size",
                                                                        Size.MEDIUM)
                                                                .forGetter(Spot::size),
                                                        range("from_middle")
                                                                .forGetter(Spot::fromMiddle),
                                                        range("temperature")
                                                                .forGetter(Spot::temperature),
                                                        range("moisture").forGetter(Spot::moisture),
                                                        range("height").forGetter(Spot::height))
                                                .apply(instance, Spot::new)))
                        .validate(Spot::check);

        private static MapCodec<Range> range(String name) {
            return Fields.optional(Range.CODEC, name, Range.ANY);
        }

        private static DataResult<Spot> check(Spot spot) {
            if (!spot.insteadOf.containsValue(true)) {
                return DataResult.error(() -> "instead_of names no biome");
            }
            if (!spot.shares.isEmpty()
                    && (spot.share.isEmpty()
                            || !spot.shares.keySet().stream()
                                    .allMatch(id -> Boolean.TRUE.equals(spot.insteadOf.get(id))))) {
                return DataResult.error(
                        () -> "shares requires share and biome ids enabled in instead_of");
            }
            return spot.share.isPresent() == spot.every.isPresent()
                    ? DataResult.error(() ->
                            "needs either share, for an ordinary biome, or every, for a rare one")
                    : DataResult.success(spot);
        }

        public String amounts() {
            StringBuilder result = new StringBuilder(percent(share.orElseThrow()));
            new java.util.TreeMap<>(shares)
                    .forEach((id, part) ->
                            result.append(", ").append(percent(part)).append(" of ").append(id));
            return result.toString();
        }

        private static String percent(double part) {
            return String.format(Locale.ROOT, "%.1f %%", 100 * part);
        }

        public boolean rare() {
            return every.isPresent();
        }
    }

    /** For a biome that no land gets by itself. */
    public static final Location NOWHERE = new Location(Map.of());

    static final Codec<Location> CODEC =
            Codec.unboundedMap(Fields.ID, Spot.CODEC).xmap(Location::new, Location::dimensions);

    /** As in a file, without what is at its default. The same for equal locations. */
    public String text() {
        return CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow().toString();
    }
}
