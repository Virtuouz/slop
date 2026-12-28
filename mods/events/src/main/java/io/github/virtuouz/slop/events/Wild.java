package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Tells the wild from where somebody lives. */
final class Wild {
    // Torches and a pillar in the wild are no home.
    private static final int MARKS = 10;

    private Wild() {}

    /**
     * Whether somebody online sleeps within so many blocks, players have built there or villagers
     * live.
     */
    static boolean homeNear(ServerLevel level, BlockPos middle, int blocks) {
        for (var player : level.getServer().getPlayerList().getPlayers()) {
            var bed = player.getRespawnPosition();
            if (bed != null
                    && player.getRespawnDimension() == level.dimension()
                    && bed.closerThan(middle, blocks)) return true;
        }
        if (level.isCloseToVillage(middle, Math.min(6, (blocks + 15) / 16))) return true;
        // Every other column and layer is enough to notice a hut.
        int marks = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -blocks; x <= blocks; x += 2) {
            for (int z = -blocks; z <= blocks; z += 2) {
                var chunk =
                        level.getChunkSource()
                                .getChunkNow((middle.getX() + x) >> 4, (middle.getZ() + z) >> 4);
                if (chunk == null) continue;
                for (int y = -4; y <= 10; y += 2) {
                    pos.setWithOffset(middle, x, y, z);
                    if (PlacedBlocks.isPlaced(chunk, pos) && ++marks >= MARKS) return true;
                }
            }
        }
        return false;
    }
}
