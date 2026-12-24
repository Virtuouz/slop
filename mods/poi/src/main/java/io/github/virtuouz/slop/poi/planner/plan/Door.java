package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** The doorway of a connection, from one spot to another. */
public record Door(int from, int to, Box box, Facing facing) {
    static final Codec<Door> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("from").forGetter(Door::from),
                                    Codec.INT.fieldOf("to").forGetter(Door::to),
                                    Box.CODEC.fieldOf("box").forGetter(Door::box),
                                    Facing.CODEC.fieldOf("facing").forGetter(Door::facing))
                            .apply(instance, Door::new));
}
