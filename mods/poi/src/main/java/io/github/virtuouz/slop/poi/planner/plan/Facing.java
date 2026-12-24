package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;

/** A side, north being towards lower z as in the game. */
public enum Facing {
    NORTH,
    EAST,
    SOUTH,
    WEST;

    static final Codec<Facing> CODEC = Names.of(Facing.class);
}
