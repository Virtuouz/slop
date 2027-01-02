package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A connection of the room map between rooms of different floors. Both rooms contain the box's
 * ground plan, so one is entered where the other is left. Flights of one stairwell have the same
 * ground plan on every floor.
 *
 * <ul>
 *   <li>{@code straight}: one or three blocks wide, one step up per block, as many steps as the
 *       floors are apart. There is a free block before the first step and after the last.
 *   <li>{@code spiral}: 3 by 3, around a post in the middle.
 *   <li>{@code ladder}: 1 by 1. It may pass floors on the way, in a shaft that opens onto none of
 *       them. It hangs on the block behind it, opposite {@code facing}. Where a room is around it
 *       there may be no wall there, so the builder sets a post; no doorway opens onto that block.
 * </ul>
 *
 * @param from as in the connection, and so is {@code to}; {@code from} may be the upper one
 * @param mark as in the connection
 * @param box from the standing height of the lower room to the headroom in the upper one
 * @param facing the side it is entered from at the bottom; a spiral is open all round
 */
public record Stairs(int from, int to, RoomMap.Mark mark, String kind, Box box, Facing facing) {
    public static final String STRAIGHT = "straight";
    public static final String SPIRAL = "spiral";
    public static final String LADDER = "ladder";

    static final Codec<Stairs> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("from").forGetter(Stairs::from),
                                    Codec.INT.fieldOf("to").forGetter(Stairs::to),
                                    RoomMap.Mark.CODEC.fieldOf("mark").forGetter(Stairs::mark),
                                    Codec.STRING.fieldOf("kind").forGetter(Stairs::kind),
                                    Box.CODEC.fieldOf("box").forGetter(Stairs::box),
                                    Facing.CODEC.fieldOf("facing").forGetter(Stairs::facing))
                            .apply(instance, Stairs::new));
}
