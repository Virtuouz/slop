package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A way between floors.
 *
 * @param kind such as spiral, straight or ladder
 * @param facing the side it is entered from at the bottom
 */
public record Stairs(String kind, Box box, Facing facing) {
    static final Codec<Stairs> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("kind").forGetter(Stairs::kind),
                                    Box.CODEC.fieldOf("box").forGetter(Stairs::box),
                                    Facing.CODEC.fieldOf("facing").forGetter(Stairs::facing))
                            .apply(instance, Stairs::new));
}
