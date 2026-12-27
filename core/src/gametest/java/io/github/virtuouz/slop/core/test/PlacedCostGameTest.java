package io.github.virtuouz.slop.core.test;

import com.sun.management.ThreadMXBean;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;

/**
 * Only the record changes. No terrain, lighting, random draws or position creation in the timings.
 */
public final class PlacedCostGameTest implements FabricGameTest {
    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final int SAMPLES = 7;

    @GameTest(template = EMPTY_STRUCTURE, batch = "placed_cost")
    public void coreTracksPlacementAndRemoval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        helper.assertTrue(!PlacedBlocks.isPlaced(level, pos), "No player placed the stone");
        PlacedBlocks.placing(() -> level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState()));
        helper.assertTrue(PlacedBlocks.isPlaced(level, pos), "Placement recorded");
        level.removeBlock(pos, false);
        helper.assertTrue(!PlacedBlocks.isPlaced(level, pos), "Mark removed with the block");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "placed_cost")
    public void costOfRecording(GameTestHelper helper) throws IOException {
        BlockPos[] all =
                BlockPos.betweenClosedStream(0, 0, 0, 15, 255, 15)
                        .map(BlockPos::immutable)
                        .toArray(BlockPos[]::new);
        Random random = new Random(221);
        measure(
                helper,
                "floor",
                Arrays.stream(all).filter(pos -> pos.getY() == 0).toArray(BlockPos[]::new));
        measure(
                helper,
                "sparse",
                Arrays.stream(all)
                        .filter(pos -> pos.getX() == 0 && pos.getZ() == 0 && pos.getY() % 16 == 0)
                        .toArray(BlockPos[]::new));
        measure(
                helper,
                "half random",
                Arrays.stream(all).filter(pos -> random.nextBoolean()).toArray(BlockPos[]::new));
        measure(helper, "full", all);
        helper.succeed();
    }

    /** A busy section, with the same amount of work on each server tick. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "placed_ticks", timeoutTicks = 160)
    public void costPerTick(GameTestHelper helper) {
        LevelChunk chunk = new LevelChunk(helper.getLevel(), new ChunkPos(0, 0));
        PlacedBlocks.set(chunk, BlockPos.ZERO, true);
        BlockPos[] positions =
                BlockPos.betweenClosedStream(0, 1, 0, 7, 1, 7)
                        .map(BlockPos::immutable)
                        .toArray(BlockPos[]::new);
        long[] nanos = new long[100];
        int warmup = 20;
        for (int i = -warmup; i < nanos.length; i++) {
            int sample = i;
            helper.runAtTickTime(
                    i + warmup + 1,
                    () -> {
                        int found = 0;
                        long start = System.nanoTime();
                        for (BlockPos pos : positions) {
                            PlacedBlocks.set(chunk, pos, true);
                            if (PlacedBlocks.isPlaced(chunk, pos)) {
                                found++;
                            }
                            PlacedBlocks.set(chunk, pos, false);
                        }
                        long elapsed = System.nanoTime() - start;
                        helper.assertTrue(found == positions.length, "All marks found");
                        if (sample >= 0) {
                            nanos[sample] = elapsed;
                        }
                        if (sample == nanos.length - 1) {
                            Arrays.sort(nanos);
                            SlopCore.LOGGER.info(
                                    "MEASURED placed per tick (100 ticks, 64 sets, reads and clears"
                                            + " each): {} ns median, {} ns p95",
                                    (nanos[49] + nanos[50]) / 2,
                                    nanos[94]);
                            helper.succeed();
                        }
                    });
        }
    }

    private static void measure(GameTestHelper helper, String workload, BlockPos[] positions)
            throws IOException {
        ServerLevel level = helper.getLevel();
        long[] unmarked = new long[SAMPLES];
        long[] allocation = new long[SAMPLES];
        long[] set = new long[SAMPLES];
        long[] get = new long[SAMPLES];
        long[] clear = new long[SAMPLES];
        // Fresh chunks include the cost of the first attachment. Discard the warmup rounds.
        for (int i = -3; i < SAMPLES; i++) {
            LevelChunk chunk = new LevelChunk(level, new ChunkPos(0, 0));
            long empty = System.nanoTime();
            for (BlockPos pos : positions) {
                PlacedBlocks.set(chunk, pos, false);
            }
            long skipped = System.nanoTime();
            long before = THREADS.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            for (BlockPos pos : positions) {
                PlacedBlocks.set(chunk, pos, true);
            }
            long written = System.nanoTime();
            long bytes = THREADS.getCurrentThreadAllocatedBytes() - before;
            int found = 0;
            long reading = System.nanoTime();
            for (BlockPos pos : positions) {
                if (PlacedBlocks.isPlaced(chunk, pos)) {
                    found++;
                }
            }
            long read = System.nanoTime();
            helper.assertTrue(found == positions.length, "All marks found");
            if (i == 0) {
                savedSizes(helper, chunk, positions, workload);
            }
            long clearing = System.nanoTime();
            for (BlockPos pos : positions) {
                PlacedBlocks.set(chunk, pos, false);
            }
            long cleared = System.nanoTime();
            if (i == 0) {
                helper.assertTrue(
                        !ChunkSerializer.write(level, chunk)
                                .getCompound("fabric:attachments")
                                .contains("slop:placed_blocks"),
                        "Last mark removed the record");
            }
            if (i >= 0) {
                unmarked[i] = skipped - empty;
                allocation[i] = bytes;
                set[i] = written - start;
                get[i] = read - reading;
                clear[i] = cleared - clearing;
            }
        }
        SlopCore.LOGGER.info(
                "MEASURED placed {} ({} marks, median of {} batches): {} bytes allocated setting,"
                        + " {} ns set, {} ns lookup, {} ns clear, {} ns clear on unmarked chunk"
                        + " per batch",
                workload,
                positions.length,
                SAMPLES,
                THREADS.isThreadAllocatedMemoryEnabled() ? median(allocation) : "unavailable",
                median(set),
                median(get),
                median(clear),
                median(unmarked));
    }

    private static void savedSizes(
            GameTestHelper helper, LevelChunk chunk, BlockPos[] positions, String workload)
            throws IOException {
        CompoundTag marked = ChunkSerializer.write(helper.getLevel(), chunk);
        var sections =
                marked.getCompound("fabric:attachments")
                        .getList("slop:placed_blocks", Tag.TAG_COMPOUND);
        int words = 0;
        for (int section = 0; section < sections.size(); section++) {
            words += sections.getCompound(section).getLongArray("bits").length;
        }
        long expected =
                Arrays.stream(positions).mapToInt(pos -> pos.getY() >> 4).distinct().count();
        helper.assertTrue(sections.size() == expected, "Only marked sections");
        int saved = compressed(marked);
        marked.remove("fabric:attachments");
        int bare = compressed(marked);
        SlopCore.LOGGER.info(
                "MEASURED placed {} ({} marks): {} bitmap bytes, {} extra compressed bytes"
                        + " ({} bare, {} marked)",
                workload,
                positions.length,
                words * Long.BYTES,
                saved - bare,
                bare,
                saved);
    }

    private static long median(long[] measurements) {
        Arrays.sort(measurements);
        return measurements[measurements.length / 2];
    }

    private static int compressed(CompoundTag tag) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var stream = new DataOutputStream(RegionFileVersion.DEFAULT.wrap(bytes))) {
            NbtIo.write(tag, stream);
        }
        return bytes.size();
    }
}
