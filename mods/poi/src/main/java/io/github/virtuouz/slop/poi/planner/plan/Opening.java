package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A hole in a wall or floor that is no door.
 *
 * @param kind such as a window or a breach
 * @param facing where it leads, or for a {@code way_out} the side its ladder is climbed from
 */
public record Opening(String kind, Box box, Facing facing) {
    /** One column from the floor of a room up through the rock to the top of the place. */
    public static final String WAY_OUT = "way_out";

    static final Codec<Opening> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("kind").forGetter(Opening::kind),
                                    Box.CODEC.fieldOf("box").forGetter(Opening::box),
                                    Facing.CODEC.fieldOf("facing").forGetter(Opening::facing))
                            .apply(instance, Opening::new));
}
