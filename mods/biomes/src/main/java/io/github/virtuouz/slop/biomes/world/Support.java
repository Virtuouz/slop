package io.github.virtuouz.slop.biomes.world;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.NyliumBlock;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/** What ground needs around it to stay as it is. */
public final class Support {
    private Support() {}

    /** Whether something has to be under it: it falls, or lets fall who steps on it. */
    static boolean falls(BlockState block) {
        return block.getBlock() instanceof Fallable || block.is(Blocks.POWDER_SNOW);
    }

    /** What the game itself would take where such a block has nothing under it. */
    static Optional<BlockState> solid(BlockState block) {
        Block solid =
                block.is(Blocks.SAND)
                        ? Blocks.SANDSTONE
                        : block.is(Blocks.RED_SAND)
                                ? Blocks.RED_SANDSTONE
                                : block.is(Blocks.POWDER_SNOW)
                                        ? Blocks.SNOW_BLOCK
                                        : concrete(block);
        return solid == Blocks.AIR ? Optional.empty() : Optional.of(solid.defaultBlockState());
    }

    private static Block concrete(BlockState powder) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(powder.getBlock());
        return id.getPath().endsWith("_concrete_powder")
                ? BuiltInRegistries.BLOCK.get(
                        id.withPath(path -> path.substring(0, path.length() - "_powder".length())))
                : Blocks.AIR;
    }

    /**
     * Caves are carved after the ground was laid. What would fall into them becomes solid then, and
     * a pool that would run out into one becomes land.
     */
    public static void holdUp(
            ChunkAccess chunk,
            CarvingMask carved,
            BiomeManager biomes,
            NoiseGeneratorSettings settings) {
        BlockState stone = settings.defaultBlock();
        int pools = settings.seaLevel() - 1;
        carved.stream(chunk.getPos())
                .filter(hole -> chunk.getBlockState(hole).isAir())
                .forEach(hole -> {
                    BlockPos over = hole.above();
                    BlockState block = chunk.getBlockState(over);
                    if (falls(block) && OwnBiome.groundOf(biomes.getBiome(over).value()) != null) {
                        chunk.setBlockState(over, solid(block).orElse(stone), false);
                    } else if (over.getY() == pools) {
                        dry(chunk, over, settings, biomes);
                    }
                    if (hole.getY() == pools) {
                        for (Direction side : Direction.Plane.HORIZONTAL) {
                            BlockPos beside = hole.relative(side);
                            if (new ChunkPos(beside).equals(chunk.getPos())) {
                                dry(chunk, beside, settings, biomes);
                            }
                        }
                    }
                });
    }

    /** Pools are one block deep, unlike most of the dimension's own water. */
    private static void dry(
            ChunkAccess chunk, BlockPos pos, NoiseGeneratorSettings settings, BiomeManager biomes) {
        if (!chunk.getBlockState(pos).is(settings.defaultFluid().getBlock())
                || !chunk.getBlockState(pos.below()).getFluidState().isEmpty()) {
            return;
        }
        GroundBlocks ground = OwnBiome.groundOf(biomes.getBiome(pos).value());
        if (ground != null && ground.has(settings.defaultFluid().getBlock())) {
            BlockState land = ground.at(pos.getY()).top;
            chunk.setBlockState(
                    pos, land == null || falls(land) ? settings.defaultBlock() : land, false);
        }
    }

    /** Whether it turns into plain dirt or netherrack under another block. */
    public static boolean lives(BlockState block) {
        return block.getBlock() instanceof SpreadingSnowyDirtBlock
                || block.getBlock() instanceof NyliumBlock;
    }
}
