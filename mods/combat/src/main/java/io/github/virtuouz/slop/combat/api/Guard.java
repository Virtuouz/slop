package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;

/**
 * How a weapon blocks, written as {@code block} in data.
 *
 * @param angle the whole opening in front, in degrees
 * @param reduction the part of the damage it prevents
 */
public record Guard(double angle, double reduction) {
    public static final Codec<Guard> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Guard>mapCodec(i ->
                                    i.group(
                                                    number("angle", 1, 360)
                                                            .fieldOf("angle")
                                                            .forGetter(Guard::angle),
                                                    number("reduction", 0, 1)
                                                            .fieldOf("reduction")
                                                            .forGetter(Guard::reduction))
                                            .apply(i, Guard::new)))
                    .codec();
}
