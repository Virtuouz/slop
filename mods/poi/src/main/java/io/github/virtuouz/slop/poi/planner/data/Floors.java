package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The storeys of a place besides the entrance's: how many there are above it and below it. A tower
 * goes up, a crypt down, an outpost neither, and a tower with a cellar both.
 */
public record Floors(IntRange up, IntRange down) {
    private static final IntRange NONE = new IntRange(0, 0);

    /** Only the one of the entrance. */
    static final Floors NOTHING = new Floors(NONE, NONE);

    /** As far up as it takes. */
    public static final Floors DEFAULT = new Floors(new IntRange(0, 8), NONE);

    static final Codec<Floors> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(IntRange.between(0, 16), "up", NONE)
                                                    .forGetter(Floors::up),
                                            Fields.optional(IntRange.between(0, 16), "down", NONE)
                                                    .forGetter(Floors::down))
                                    .apply(instance, Floors::new)));
}
