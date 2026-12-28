package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/** Trial: moves the Overworld's depth gradient, evenly or as one basin per rare land. */
public record Shape(double raise, Optional<Basin> basin) {
    public static final double LIMIT = 8;

    /** All in blocks. The slope is how wide the way down is, in so many terraces. */
    public record Basin(int depth, int floor, int slope, int terraces) {
        static final Codec<Basin> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Codec.intRange(4, 48)
                                                        .fieldOf("depth")
                                                        .forGetter(Basin::depth),
                                                Codec.intRange(8, 160)
                                                        .fieldOf("floor")
                                                        .forGetter(Basin::floor),
                                                Codec.intRange(8, 160)
                                                        .fieldOf("slope")
                                                        .forGetter(Basin::slope),
                                                Codec.intRange(1, 12)
                                                        .fieldOf("terraces")
                                                        .forGetter(Basin::terraces))
                                        .apply(instance, Basin::new)));

        public int radius() {
            return floor + slope;
        }
    }

    static final Codec<Shape> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(
                                                            Codec.doubleRange(-LIMIT, LIMIT),
                                                            "raise",
                                                            0.0)
                                                    .forGetter(Shape::raise),
                                            Fields.optional(Basin.CODEC, "basin")
                                                    .forGetter(Shape::basin))
                                    .apply(instance, Shape::new)));
}
