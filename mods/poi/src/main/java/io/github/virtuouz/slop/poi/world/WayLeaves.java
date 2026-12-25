package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.world.outside.OutsideBuilder;
import java.util.ArrayDeque;
import java.util.Queue;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Keeps leaves off the way into a place. A tree of a neighboring chunk may be grown after the place
 * is built, so this waits until a new chunk is complete.
 */
final class WayLeaves {
    /** Chunks looked at in one tick. */
    private static final int PER_TICK = 4;

    private record Waiting(ServerLevel level, ChunkPos chunk) {}

    private static final Queue<Waiting> WAITING = new ArrayDeque<>();

    private WayLeaves() {}

    static void register() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            // Only chunks that no one has stayed in: what players grow later is theirs.
            if (chunk.getInhabitedTime() == 0
                    && chunk.getAllReferences().keySet().stream()
                            .anyMatch(PoiStructure.class::isInstance)) {
                WAITING.add(new Waiting(level, chunk.getPos()));
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(WayLeaves::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
    }

    private static void tick(MinecraftServer server) {
        for (int i = 0; i < PER_TICK && !WAITING.isEmpty(); i++) {
            Waiting next = WAITING.remove();
            for (StructureStart start :
                    next.level()
                            .structureManager()
                            .startsForStructure(next.chunk(), PoiStructure.class::isInstance)) {
                for (StructurePiece piece : start.getPieces()) {
                    if (piece instanceof PlanPiece plan && plan.saved() != null) {
                        cut(next.level(), plan.saved(), next.chunk());
                    }
                }
            }
        }
    }

    /** Takes the leaves and vines that grew of themselves off the way, inside the chunk. */
    static void cut(ServerLevel level, SavedPlace place, ChunkPos chunk) {
        for (BlockPos pos : OutsideBuilder.walked(place)) {
            if (pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z) {
                BlockState state = level.getBlockState(pos);
                boolean grown =
                        state.getBlock() instanceof LeavesBlock
                                ? !state.getValue(LeavesBlock.PERSISTENT)
                                : state.getBlock() instanceof VineBlock;
                if (grown) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
