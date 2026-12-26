package io.github.virtuouz.slop.biomes.world;

import io.github.virtuouz.slop.biomes.data.Ground.Face;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** The seeds are fixed, so each of these gives the same numbers every time. */
public final class PatchGameTest implements FabricGameTest {
    private static final int SIDE = 1500;

    /** Patches lie over each other, and the first wins. Still each gets the share it asks for. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void eachGetsItsShare(GameTestHelper helper) {
        List<GroundBlocks.Patch> patches =
                List.of(
                        patch(Blocks.MUD, 0.3, 12, false, false),
                        patch(Blocks.CLAY, 0.3, 8, false, true),
                        patch(Blocks.CALCITE, 0.1, 25, true, false),
                        patch(Blocks.TUFF, 0.05, 20, true, true),
                        patch(Blocks.GRAVEL, 0.1, 1, false, false));
        for (long seed : new long[] {1, 376}) {
            int[] counts = new int[patches.size()];
            GroundBlocks.Placed[] placed = placed(patches);
            GroundNoise noise = noise(helper, seed);
            for (int x = 0; x < SIDE; x++) {
                for (int z = 0; z < SIDE; z++) {
                    for (int i = 0; i < placed.length; i++) {
                        if (placed[i].covers(noise, x, z)) {
                            counts[i]++;
                            break;
                        }
                    }
                }
            }
            for (int i = 0; i < counts.length; i++) {
                double share = counts[i] / (double) (SIDE * SIDE);
                double asked = patches.get(i).share();
                helper.assertTrue(
                        Math.abs(share - asked) < 0.02 + asked * 0.1,
                        patches.get(i).block() + " got " + share + " instead of " + asked);
            }
        }
        helper.succeed();
    }

    /** Along a line, spots of a fifth of the land are about as long as their size. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void sizeIsInBlocks(GameTestHelper helper) {
        GroundNoise noise = noise(helper, 376);
        for (int size : new int[] {8, 20, 60}) {
            GroundBlocks.Placed spots =
                    placed(List.of(patch(Blocks.MUD, 0.2, size, false, false)))[0];
            int covered = 0;
            int begun = 0;
            for (int z = 0; z < 200; z++) {
                boolean before = false;
                for (int x = 0; x < 8000; x++) {
                    boolean now = spots.covers(noise, x, z * 97);
                    covered += now ? 1 : 0;
                    begun += now && !before ? 1 : 0;
                    before = now;
                }
            }
            double length = covered / (double) begun;
            helper.assertTrue(
                    length > size * 0.6 && length < size * 1.4, size + " became " + length);
        }
        helper.succeed();
    }

    private static GroundBlocks.Patch patch(
            Block block, double share, int size, boolean veins, boolean frayed) {
        BlockState state = block.defaultBlockState();
        return new GroundBlocks.Patch(state, share, size, veins, frayed, 1);
    }

    private static GroundBlocks.Placed[] placed(List<GroundBlocks.Patch> patches) {
        return new GroundBlocks(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        Map.of(Face.TOP, patches),
                        Map.of())
                .patches(Face.TOP);
    }

    private static GroundNoise noise(GameTestHelper helper, long seed) {
        var access = helper.getLevel().registryAccess();
        return GroundNoise.of(
                RandomState.create(
                        access.registryOrThrow(Registries.NOISE_SETTINGS)
                                .getOrThrow(NoiseGeneratorSettings.OVERWORLD),
                        access.lookupOrThrow(Registries.NOISE),
                        seed));
    }
}
