package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.growth.Grower;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

public final class WingwoodGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "plant_support")
    public void barkAndBranches(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(4, 20, 4));
        for (BlockPos p :
                BlockPos.betweenClosed(center.offset(-6, -1, -6), center.offset(6, -1, 6))) {
            level.setBlock(p, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
        }
        var tree = Assembler.thing(level.getServer().getResourceManager(), "slop_blocks_test:host");
        helper.assertTrue(Grower.place(level, tree, center, 626), "host needs room");
        var pod = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("slop_blocks:hushpod"));
        var shelf = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("slop_blocks:mothshelf"));
        int hanging = 0, shelves = 0;
        for (BlockPos p :
                BlockPos.betweenClosed(center.offset(-6, 0, -6), center.offset(6, 14, 6))) {
            var state = level.getBlockState(p);
            if (state.is(pod) || state.is(shelf)) {
                helper.assertTrue(state.canSurvive(level, p), "unsupported " + state);
                if (state.is(pod)) hanging++;
                else shelves++;
            }
        }
        helper.assertTrue(hanging > 0 && shelves > 0, "pods=" + hanging + " shelves=" + shelves);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wingwood", timeoutTicks = 300)
    public void darkBetweenPlants(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(4, 20, 4));
        // Include the gaps between nine patches and the full reach of their light.
        int spacing = 22;
        int radius = spacing + 7 + 6; // patch radius and light from a level-seven plant
        int wall = radius + 1;
        int area = (2 * radius + 1) * (2 * radius + 1);
        for (BlockPos p :
                BlockPos.betweenClosed(
                        center.offset(-wall, -1, -wall), center.offset(wall, 5, wall))) {
            var d = p.subtract(center);
            boolean shell = Math.abs(d.getX()) == wall || Math.abs(d.getZ()) == wall;
            Block block = shell ? Blocks.STONE : d.getY() < 0 ? Blocks.MOSS_BLOCK : Blocks.AIR;
            level.setBlock(p, block.defaultBlockState(), 2);
        }
        var patch = Assembler.thing(level.getServer().getResourceManager(), "slop_biomes:lilacs");
        helper.assertTrue(Grower.place(level, patch, center, 626), "patch empty");
        var coil = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("slop_blocks:coiltongue"));
        helper.assertTrue(level.getBlockState(center).is(coil), "missing Coiltongue in the middle");
        int seed = 626;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) {
                    Grower.place(level, patch, center.offset(x * spacing, 0, z * spacing), ++seed);
                }
            }
        }
        // A roof would itself be the ground to the Overworld grower.
        for (BlockPos p :
                BlockPos.betweenClosed(
                        center.offset(-wall, 3, -wall), center.offset(wall, 3, wall)))
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);

        // GameTest ticks can outrun the light worker. Wait for the roof and plants in every
        // chunk, including the walls outside the test structure.
        var engine = level.getChunkSource().getLightEngine();
        var from = new ChunkPos(center.offset(-wall, 0, -wall));
        var to = new ChunkPos(center.offset(wall, 0, wall));
        var lighting =
                CompletableFuture.allOf(
                                ChunkPos.rangeClosed(from, to)
                                        .map(chunk -> engine.waitForPendingTasks(chunk.x, chunk.z))
                                        .toArray(CompletableFuture<?>[]::new))
                        .orTimeout(15, TimeUnit.SECONDS);
        level.getServer()
                .managedBlock(() -> {
                    engine.tryScheduleUpdate();
                    return lighting.isDone();
                });
        lighting.join();

        int plants = 0, dark = 0, spawn = 0;
        BlockPos site = null;
        var random = RandomSource.create(626);
        for (BlockPos p :
                BlockPos.betweenClosed(
                        center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))) {
            int light = level.getBrightness(LightLayer.BLOCK, p);
            helper.assertTrue(level.getBrightness(LightLayer.SKY, p) == 0, "roof lighting");
            if (level.getBlockState(p).getLightEmission() > 0) {
                plants++;
                helper.assertTrue(
                        light == (level.getBlockState(p).is(coil) ? 7 : 6)
                                && level.getBrightness(LightLayer.BLOCK, p.east(3)) >= 3,
                        "wrong plant or nearby ground light");
            }
            if (light == 0) dark++;
            if (SpawnPlacements.isSpawnPositionOk(EntityType.ZOMBIE, level, p)
                    && SpawnPlacements.checkSpawnRules(
                            EntityType.ZOMBIE, level, MobSpawnType.NATURAL, p, random)) {
                helper.assertTrue(light == 0, "spawn in light");
                spawn++;
                if (site == null) site = p.immutable();
            }
        }
        helper.assertTrue(
                plants >= 200 && spawn == dark && spawn > area / 2,
                "plants=" + plants + " spawn=" + spawn);
        var zombie = EntityType.ZOMBIE.spawn(level, site, MobSpawnType.NATURAL);
        helper.assertTrue(zombie != null && zombie.isAlive(), "zombie in the patch");
        zombie.discard();
        LoggerFactory.getLogger("slop_blocks")
                .info(
                        "Wingwood patches: {} plants, {} dark, {} zombie sites of {}",
                        plants,
                        dark,
                        spawn,
                        area);
        helper.succeed();
    }
}
