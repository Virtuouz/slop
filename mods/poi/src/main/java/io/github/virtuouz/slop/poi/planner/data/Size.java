package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Blocks, inside the walls for a room and over everything for a place. */
public record Size(IntRange width, IntRange length, IntRange height) {
    static final Codec<Size> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(IntRange.between(1), "width")
                                                    .forGetter(Size::width),
                                            Fields.required(IntRange.between(1), "length")
                                                    .forGetter(Size::length),
                                            Fields.required(IntRange.between(1), "height")
                                                    .forGetter(Size::height))
                                    .apply(instance, Size::new)));

    /** Without a height, for what has as many storeys as its floors say. */
    static final Codec<Size> FLAT =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(IntRange.between(5, 127), "width")
                                                    .forGetter(Size::width),
                                            Fields.required(IntRange.between(5, 127), "length")
                                                    .forGetter(Size::length))
                                    .apply(
                                            instance,
                                            (width, length) ->
                                                    new Size(width, length, IntRange.ANY))));
}
