package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Both ends included. */
public record IntRange(int min, int max) {
    /** A count that may be left open at either end. */
    public static final IntRange ANY = new IntRange(0, Integer.MAX_VALUE);

    /** {@code {"min": 1, "max": 3}}, both needed. */
    static Codec<IntRange> between(int lowest) {
        return between(lowest, Integer.MAX_VALUE);
    }

    static Codec<IntRange> between(int lowest, int highest) {
        Codec<Integer> value = Codec.intRange(lowest, highest);
        return checked(
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(value, "min")
                                                        .forGetter(IntRange::min),
                                                Fields.required(value, "max")
                                                        .forGetter(IntRange::max))
                                        .apply(instance, IntRange::new))));
    }

    /** Like {@link #between}, but either end may be left out. */
    static Codec<IntRange> open() {
        return checked(
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(atLeast(0), "min", ANY.min)
                                                        .forGetter(IntRange::min),
                                                Fields.optional(atLeast(0), "max", ANY.max)
                                                        .forGetter(IntRange::max))
                                        .apply(instance, IntRange::new))));
    }

    private static Codec<Integer> atLeast(int lowest) {
        return Codec.intRange(lowest, Integer.MAX_VALUE);
    }

    private static Codec<IntRange> checked(Codec<IntRange> codec) {
        return codec.validate(range ->
                range.min <= range.max
                        ? DataResult.success(range)
                        : DataResult.error(() -> "min is larger than max"));
    }
}
