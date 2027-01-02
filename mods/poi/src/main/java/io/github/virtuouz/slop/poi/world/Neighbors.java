package io.github.virtuouz.slop.poi.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Whether the land next to a block is there. A vault or a trial spawner that changes asks the
 * blocks around it, and by a chunk that is only being made the whole server then waited for it: up
 * to 6.6 seconds in one tick, measured beside a very large dungeon.
 */
public final class Neighbors {
    /** A comparator is told through one block. */
    private static final int REACH = 2;

    private Neighbors() {}

    public static boolean there(ServerLevel level, BlockPos pos) {
        for (int x = (pos.getX() - REACH) >> 4; x <= (pos.getX() + REACH) >> 4; x++) {
            for (int z = (pos.getZ() - REACH) >> 4; z <= (pos.getZ() + REACH) >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
