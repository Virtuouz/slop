package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;

/** How far to move the Overworld's depth gradient, in blocks. */
public record Shape(double raise) {
    public static final double LIMIT = 8;

    static final Codec<Shape> CODEC =
            Fields.strict(
                    Fields.optional(Codec.doubleRange(-LIMIT, LIMIT), "raise", 0.0)
                            .xmap(Shape::new, Shape::raise));
}
