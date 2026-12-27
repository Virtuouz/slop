package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ResetReport;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.EndGatewayConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The shipped area on a real End island that was built over before the mod was there. */
public final class ResetEndGameTest implements FabricGameTest {
    private static final AABB LOADED = new AABB(-64, 0, -64, 112, 256, 80);
    private static final int RADIUS = 192;

    private static List<ChunkPos> chunks() {
        return ChunkPos.rangeClosed(new ChunkPos(-4, -4), new ChunkPos(6, 4)).toList();
    }

    private static void load(ServerLevel end) {
        chunks().forEach(chunk -> end.setChunkForced(chunk.x, chunk.z, true));
        long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (!chunks().stream()
                .allMatch(c -> end.isPositionEntityTicking(c.getWorldPosition()))) {
            if (System.nanoTime() > giveUp) {
                throw new GameTestAssertException("the End didn't load");
            }
            if (!end.getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
    }

    /** Every block of the loaded chunks that is in the area. */
    private static Map<BlockPos, Block> blocks(ServerLevel end) {
        Map<BlockPos, Block> found = new HashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (ChunkPos chunk : chunks()) {
            var loaded = end.getChunk(chunk.x, chunk.z);
            for (int index = 0; index < loaded.getSectionsCount(); index++) {
                if (loaded.getSection(index).hasOnlyAir()) {
                    continue;
                }
                int bottom = end.getSectionYFromSectionIndex(index) << 4;
                for (int i = 0; i < 4096; i++) {
                    pos.set(
                            chunk.getMinBlockX() + (i & 15),
                            bottom + (i >> 8),
                            chunk.getMinBlockZ() + (i >> 4 & 15));
                    Block block = loaded.getBlockState(pos).getBlock();
                    if (block != Blocks.AIR
                            && (long) pos.getX() * pos.getX() + (long) pos.getZ() * pos.getZ()
                                    <= RADIUS * RADIUS) {
                        found.put(pos.immutable(), block);
                    }
                }
            }
        }
        return found;
    }

    private static BlockPos surface(ServerLevel end, int x, int z) {
        return new BlockPos(x, end.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
    }

    private static void put(ServerLevel end, BlockPos pos, Block block) {
        Arena.set(end, pos, block.defaultBlockState());
    }

    /**
     * The entities of a chunk that was saved come after its blocks, and only when the level ticks.
     * Waiting for them within a tick would never end, so the test starts some ticks later.
     */
    private static boolean hasEntities(ServerLevel end) {
        return chunks().stream().allMatch(c -> end.areEntitiesLoaded(c.toLong()));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_end", timeoutTicks = 2400)
    public void theIslandStaysAndAllThatWasBuiltGoes(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        load(end);
        Runnable[] checks = new Runnable[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (!hasEntities(end)) {
                        // Test ticks don't wait, so a slow disk could use them all up.
                        LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(50));
                        throw new GameTestAssertException("no entities in the End yet");
                    }
                })
                .thenExecute(() -> checks[0] = buildAndReset(helper, end))
                .thenWaitUntil(() -> checks[0].run())
                .thenSucceed();
    }

    /** Returns what has to hold once the reset is done. */
    private static Runnable buildAndReset(GameTestHelper helper, ServerLevel end) {
        // In a world that was used before, its drops would be counted with this chest's.
        end.getEntitiesOfClass(ItemEntity.class, LOADED).forEach(ItemEntity::discard);
        var generator = end.getChunkSource().getGenerator();
        // What the dragon fight adds to the island.
        BlockPos middle = surface(end, 0, 0);
        new EndPodiumFeature(true)
                .place(FeatureConfiguration.NONE, end, generator, end.getRandom(), middle);
        put(end, middle.above(4), Blocks.DRAGON_EGG);
        BlockPos gateway = new BlockPos(96, 75, 0);
        Feature.END_GATEWAY.place(
                EndGatewayConfiguration.delayedExitSearch(),
                end,
                generator,
                end.getRandom(),
                gateway);
        EndPlatformFeature.createEndPlatform(end, new BlockPos(100, 49, 0), false);
        // A player dug a hole, before anything else.
        BlockPos hole = surface(end, -20, -20).below();
        put(end, hole, Blocks.AIR);

        Map<BlockPos, Block> island = blocks(end);
        var spikes = SpikeFeature.getSpikesForLevel(end);
        int crystals = end.getEntitiesOfClass(EndCrystal.class, LOADED).size();
        helper.assertTrue(crystals == spikes.size(), "Crystals " + crystals);
        helper.assertTrue(island.containsValue(Blocks.IRON_BARS), "A cage");

        BlockPos house = surface(end, 20, 20);
        for (BlockPos pos : BlockPos.betweenClosed(house, house.offset(7, 4, 7))) {
            put(end, pos, Blocks.COBBLESTONE);
        }
        BlockPos chest = house.above(5);
        Arena.fill(end, chest, Blocks.CHEST.defaultBlockState(), new ItemStack(Items.DIAMOND, 3));
        // Where towers have their things, but not the towers.
        var tower = spikes.get(0);
        BlockPos top = new BlockPos(tower.getCenterX(), tower.getHeight(), tower.getCenterZ());
        put(end, top.offset(tower.getRadius() + 2, -5, 0), Blocks.OBSIDIAN);
        put(end, top.above(6), Blocks.OBSIDIAN);
        put(end, top.above(7), Blocks.IRON_BARS);
        put(end, house.above(12), Blocks.OBSIDIAN);
        put(end, house.above(13), Blocks.TORCH);
        put(end, house.above(14), Blocks.END_PORTAL);
        for (BlockPos pos : BlockPos.betweenClosed(-60, 100, 30, 100, 100, 31)) {
            put(end, pos, Blocks.OAK_PLANKS);
        }
        put(end, new BlockPos(100, 49, 0), Blocks.CRAFTING_TABLE);
        EndCrystal extra = EntityType.END_CRYSTAL.create(end);
        extra.moveTo(house.getX() + 2.5, house.getY() + 6, house.getZ() + 2.5);
        end.addFreshEntity(extra);
        // End stone is the island's, unless someone was seen placing it.
        BlockPos old = surface(end, -30, 25).above(3);
        put(end, old, Blocks.END_STONE);
        island.put(old, Blocks.END_STONE);
        BlockPos seen = old.east(2);
        PlacedBlocks.placing(
                () -> end.setBlockAndUpdate(seen, Blocks.END_STONE.defaultBlockState()));

        BlockPos elsewhere = new BlockPos(20, 100, 20);
        ServerLevel overworld = helper.getLevel();
        overworld.getChunk(elsewhere);
        overworld.setBlockAndUpdate(elsewhere, Blocks.COBBLESTONE.defaultBlockState());

        List<ResetReport> last = new ArrayList<>();
        int[] restarts = new int[1];
        boolean[] started = new boolean[1];
        ArenaReset.onFinished((level, report) -> {
            if (level == end && report.area().equals(SlopBosses.id("end_island"))) {
                last.add(report);
            }
        });
        helper.runAfterDelay(
                5,
                () -> {
                    var refused =
                            ArenaReset.start(
                                    end,
                                    SlopBosses.id("end_island"),
                                    new Sweep(
                                            List.of(new Vec3(-192, 0, 0), new Vec3(192, 0, 0)),
                                            200));
                    helper.assertTrue(refused.isEmpty(), refused.orElse(""));
                    started[0] = true;
                });
        helper.onEachTick(() ->
                ArenaReset.progress(end)
                        .ifPresent(progress -> {
                            // Twice in the middle, some way apart.
                            if (progress.blockCount() > 100 + 200 * restarts[0]
                                    && restarts[0] < 2) {
                                restarts[0]++;
                                Arena.restart(end);
                            }
                        }));
        return () -> {
            helper.assertTrue(started[0] && !last.isEmpty(), "Not done yet");
            ResetReport report = last.get(0);
            helper.assertTrue(restarts[0] == 2, "Restarts " + restarts[0]);
            Map<BlockPos, Block> now = blocks(end);
            List<String> wrong = new ArrayList<>();
            island.forEach((pos, block) -> {
                if (now.get(pos) != block) {
                    wrong.add("lost " + block + " at " + pos.toShortString());
                }
            });
            now.forEach((pos, block) -> {
                if (!island.containsKey(pos)) {
                    wrong.add("left " + block + " at " + pos.toShortString());
                }
            });
            helper.assertTrue(
                    wrong.isEmpty(),
                    wrong.size() + ": " + wrong.subList(0, Math.min(8, wrong.size())));
            helper.assertTrue(end.getBlockState(hole).isAir(), "The hole stays");
            int left = end.getEntitiesOfClass(EndCrystal.class, LOADED).size();
            helper.assertTrue(left == crystals, "Crystals " + left);
            int diamonds = Arena.dropped(end, chest, 16, Items.DIAMOND);
            helper.assertTrue(diamonds == 81, "Diamonds " + diamonds);
            helper.assertTrue(report.stacks() == 27, "Stacks " + report.stacks());
            helper.assertTrue(report.notLoaded() > 100, "Not loaded " + report.notLoaded());
            helper.assertTrue(
                    end.getChunkSource().getChunkNow(0, 10) == null, "Nothing was loaded");
            helper.assertTrue(
                    overworld.getBlockState(elsewhere).is(Blocks.COBBLESTONE), "Other dimension");
            SlopBosses.LOGGER.info(
                    "MEASURED End island: {} blocks removed, {} ticks, longest share {} ms",
                    report.blockCount(),
                    report.ticks(),
                    report.maxTickNanos() / 1_000_000.0);
            chunks().forEach(c -> end.setChunkForced(c.x, c.z, false));
        };
    }
}
