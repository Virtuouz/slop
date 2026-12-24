package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** The space of a spot on the room map, inside its walls. */
public record Room(int spot, Box box) {
    static final Codec<Room> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("spot").forGetter(Room::spot),
                                    Box.CODEC.fieldOf("box").forGetter(Room::box))
                            .apply(instance, Room::new));
}
