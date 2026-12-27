package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.util.Iterator;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The event circle stays put even when the spawn ring is centered on the house. */
record Home(BlockPos center, int width) {
    static BlockState state(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? Blocks.BARRIER.defaultBlockState() : chunk.getBlockState(pos);
    }

    static final class Cache {
        private final LinkedHashMap<GlobalPos, Survey> recent = new LinkedHashMap<>();

        Survey near(ServerPlayer player, int radius) {
            var bed = player.getRespawnPosition();
            var level = player.serverLevel();
            int distance = Math.min(24, radius / 2);
            if (bed == null
                    || player.getRespawnDimension() != level.dimension()
                    || !bed.closerToCenterThan(player.position(), distance)) return null;
            var key = GlobalPos.of(level.dimension(), bed);
            var survey = recent.get(key);
            if (survey == null || level.getGameTime() >= survey.expires) {
                survey = new Survey(bed, level.getGameTime() + 6000);
                recent.put(key, survey);
                if (recent.size() > 256) recent.pollFirstEntry();
            }
            return survey;
        }
    }

    static final class Survey {
        private final BlockPos bed;
        private final long expires;
        private final Iterator<BlockPos> blocks;
        private int marks;
        private int width;
        private int lastTick = -1;

        Survey(BlockPos bed, long expires) {
            this.bed = bed;
            this.expires = expires;
            blocks = BlockPos.betweenClosed(bed.offset(-8, -2, -8), bed.offset(8, 2, 8)).iterator();
        }

        boolean ready(ServerLevel level, int tick) {
            if (lastTick != tick) {
                lastTick = tick;
                for (int i = 0; i < 64 && blocks.hasNext(); i++) {
                    var p = blocks.next();
                    if (!PlacedBlocks.isPlaced(level, p)) continue;
                    marks++;
                    width =
                            Math.max(
                                    width,
                                    Math.max(
                                            Math.abs(p.getX() - bed.getX()),
                                            Math.abs(p.getZ() - bed.getZ())));
                }
            }
            return !blocks.hasNext();
        }

        Home result(BlockPos fallback) {
            return marks >= 12 ? new Home(bed, width) : new Home(fallback, 0);
        }
    }
}
