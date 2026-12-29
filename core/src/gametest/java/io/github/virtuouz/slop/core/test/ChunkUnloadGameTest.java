package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.test.mixin.ChunkMapAccessor;
import java.util.Comparator;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * A server that stops works on its queue of unloads until that is empty. The game then tried for
 * ever to unload a chunk that was in use again, and nothing was saved.
 */
public final class ChunkUnloadGameTest implements FabricGameTest {
    private static final TicketType<ChunkPos> HOLD =
            TicketType.create("slop_core_test", Comparator.comparingLong(ChunkPos::toLong));
    // Far from every other test, which hold chunks of their own.
    private static final ChunkPos FIRST = new ChunkPos(-1250, -1250);
    private static final ChunkPos BESIDE = new ChunkPos(-1249, -1250);
    private static final BlockPos MARK = FIRST.getBlockAt(7, 100, 7);
    // Far more than a level has chunks to look at; the game went on until it was told to stop.
    private static final int TOO_OFTEN = 100_000;

    private int step;
    private String wrong;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 20000)
    public void unloadOfChunkInUseAgainEnds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerChunkCache chunks = level.getChunkSource();
        ChunkMapAccessor map = (ChunkMapAccessor) chunks.chunkMap;
        long first = FIRST.toLong();
        chunks.addRegionTicket(HOLD, FIRST, 0, FIRST);
        helper.succeedWhen(() -> {
            // Ticks of a test server take no time when little else runs; chunks do.
            if (step < 2) LockSupport.parkNanos(2_000_000);
            if (step == 0) {
                LevelChunk chunk = chunks.getChunkNow(FIRST.x, FIRST.z);
                ChunkHolder holder = map.slopCoreTest$held().get(first);
                helper.assertTrue(chunk != null, "The first chunk isn't there yet");
                helper.assertTrue(holder.getGenerationRefCount() == 0, "Still being made");
                step = 1;
                chunk.setBlockState(MARK, Blocks.GOLD_BLOCK.defaultBlockState(), false);

                // A tick without time to spare takes the chunk out, and leaves its unload queued.
                chunks.removeRegionTicket(HOLD, FIRST, 0, FIRST);
                for (int i = 0; i < 20 && !map.slopCoreTest$leaving().containsKey(first); i++) {
                    chunks.tick(() -> false, false);
                }
                must(map.slopCoreTest$leaving().get(first) == holder, "Not about to be unloaded");

                // Its neighbour is asked for, which needs it again, and this thread to get ready.
                // Then the queue is worked on as a stopping server does, but not without end.
                chunks.addRegionTicket(HOLD, BESIDE, 0, BESIDE);
                int[] asked = {0};
                chunks.tick(() -> asked[0]++ < TOO_OFTEN, false);
                chunks.removeRegionTicket(HOLD, BESIDE, 0, BESIDE);
                must(map.slopCoreTest$held().get(first) == holder, "Not in use again");
                must(holder.getGenerationRefCount() > 0, "Nothing is loaded around it");
                must(
                        asked[0] < TOO_OFTEN,
                        "The unload of a chunk in use again was tried without end");
            }
            helper.assertTrue(wrong == null, wrong);
            if (step == 1) {
                // Nobody needs it any more, so it is written and let go as always.
                helper.assertTrue(
                        !map.slopCoreTest$held().containsKey(first)
                                && !map.slopCoreTest$leaving().containsKey(first),
                        "The first chunk is still held");
                step = 2;
            }
            helper.assertTrue(
                    level.getBlockState(MARK).is(Blocks.GOLD_BLOCK),
                    "What was built in the chunk wasn't saved");
        });
    }

    /** What went wrong once stays wrong: the steps before it can't be taken again. */
    private void must(boolean right, String otherwise) {
        if (!right && wrong == null) {
            wrong = otherwise;
        }
    }
}
