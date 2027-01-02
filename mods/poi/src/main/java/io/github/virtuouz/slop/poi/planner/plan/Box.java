package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** A block of space, from its lowest corner. */
public record Box(Pos from, int width, int height, int length) {
    public static final Codec<Box> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Pos.CODEC.fieldOf("from").forGetter(Box::from),
                                    Codec.INT.fieldOf("width").forGetter(Box::width),
                                    Codec.INT.fieldOf("height").forGetter(Box::height),
                                    Codec.INT.fieldOf("length").forGetter(Box::length))
                            .apply(instance, Box::new));
}
