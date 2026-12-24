package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A connection of the room map between two rooms of one floor.
 *
 * @param from as in the connection, and so is {@code to}
 * @param mark as in the connection: what a locked, hidden or shortcut door is built as
 * @param box the doorway in the wall of {@code from}, where the door itself belongs
 * @param passage the rest of the way to {@code to} if the rooms share no wall, box by box; empty
 *     for a door between two rooms side by side
 * @param facing the side of {@code from} the doorway is on
 */
public record Door(
        int from, int to, RoomMap.Mark mark, Box box, List<Box> passage, Facing facing) {
    public Door {
        passage = List.copyOf(passage);
    }

    static final Codec<Door> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("from").forGetter(Door::from),
                                    Codec.INT.fieldOf("to").forGetter(Door::to),
                                    RoomMap.Mark.CODEC.fieldOf("mark").forGetter(Door::mark),
                                    Box.CODEC.fieldOf("box").forGetter(Door::box),
                                    Box.CODEC.listOf().fieldOf("passage").forGetter(Door::passage),
                                    Facing.CODEC.fieldOf("facing").forGetter(Door::facing))
                            .apply(instance, Door::new));
}
