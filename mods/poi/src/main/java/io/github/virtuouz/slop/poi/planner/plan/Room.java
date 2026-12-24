package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * The space of a spot on the room map, inside its walls.
 *
 * @param floor the storey: 0 is the entrance's, above it counts up and below it down
 * @param outer the sides with a wall that has the open air beyond, at least in part; none below
 *     ground
 */
public record Room(int spot, Box box, int floor, List<Facing> outer) {
    public Room {
        outer = List.copyOf(outer);
    }

    static final Codec<Room> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("spot").forGetter(Room::spot),
                                    Box.CODEC.fieldOf("box").forGetter(Room::box),
                                    Codec.INT.fieldOf("floor").forGetter(Room::floor),
                                    Facing.CODEC.listOf().fieldOf("outer").forGetter(Room::outer))
                            .apply(instance, Room::new));
}
