package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A hole in a wall or floor that is no door.
 *
 * @param kind such as a window or a breach
 */
public record Opening(String kind, Box box, Facing facing) {
    static final Codec<Opening> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("kind").forGetter(Opening::kind),
                                    Box.CODEC.fieldOf("box").forGetter(Opening::box),
                                    Facing.CODEC.fieldOf("facing").forGetter(Opening::facing))
                            .apply(instance, Opening::new));
}
