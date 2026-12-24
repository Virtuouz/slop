package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** A block, counted from the site's corner. y is 0 at the entrance's floor. */
public record Pos(int x, int y, int z) {
    static final Codec<Pos> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("x").forGetter(Pos::x),
                                    Codec.INT.fieldOf("y").forGetter(Pos::y),
                                    Codec.INT.fieldOf("z").forGetter(Pos::z))
                            .apply(instance, Pos::new));
}
