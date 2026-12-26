package io.github.virtuouz.slop.biomes.world;

import io.github.virtuouz.slop.biomes.data.Ground;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.jetbrains.annotations.Nullable;

/**
 * Lays the ground of our biomes over what the dimension's own rules say. Everywhere else it passes
 * those on as they are. It only exists while a chunk is made and is never saved.
 */
public record GroundRule(SurfaceRules.RuleSource dimension) implements SurfaceRules.RuleSource {
    /** A drop of so many blocks over two is a cliff, as for the game. */
    private static final int STEEP = 4;

    @Override
    public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
        throw new UnsupportedOperationException("only for making chunks");
    }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        SurfaceRules.SurfaceRule usual = dimension.apply(context);
        // The Nether, the End and worlds of islands don't say where their surface is. There every
        // floor is one. Elsewhere the floors of caves stay stone.
        boolean cavesApart =
                context.randomState.router().initialDensityWithoutJaggedness().maxValue() > 0;
        return (x, y, z) -> {
            BlockState state = usual.tryApply(x, y, z);
            // Cheap questions first: this is asked for every block of stone.
            if (context.stoneDepthAbove > Ground.DEEPEST + 1) {
                return state;
            }
            GroundBlocks ground = OwnBiome.groundOf(context.biome.get().value());
            if (ground == null
                    || context.stoneDepthAbove > ground.depth() + 1
                    || state != null && state.is(Blocks.BEDROCK)
                    || cavesApart && y < context.getMinSurfaceLevel()) {
                return state;
            }
            BlockState ours = block(ground, context, x, y, z);
            return ours == null ? state : ours;
        };
    }

    private static @Nullable BlockState block(
            GroundBlocks ground, SurfaceRules.Context context, int x, int y, int z) {
        int floor = y + context.stoneDepthAbove - 1;
        // The water's height is that of the first block above it.
        if (ground.underWater() != null
                && context.waterHeight != Integer.MIN_VALUE
                && floor < context.waterHeight - 1) {
            return ground.underWater();
        }
        if (ground.cliff() != null && steep(context.chunk, x & 15, z & 15)) {
            return ground.cliff();
        }
        if (context.stoneDepthAbove > 1) {
            return ground.below();
        }
        for (GroundBlocks.Patch patch : ground.patches()) {
            double noise = context.randomState.getOrCreateNoise(patch.noise()).getValue(x, 0, z);
            if (noise >= patch.min() && noise <= patch.max()) {
                return patch.block();
            }
        }
        return ground.top();
    }

    private static boolean steep(ChunkAccess chunk, int x, int z) {
        return Math.abs(height(chunk, x - 1, z) - height(chunk, x + 1, z)) >= STEEP
                || Math.abs(height(chunk, x, z - 1) - height(chunk, x, z + 1)) >= STEEP;
    }

    /** Neighboring chunks may not be there yet, so at the edge it is this chunk's last column. */
    private static int height(ChunkAccess chunk, int x, int z) {
        return chunk.getHeight(
                Heightmap.Types.WORLD_SURFACE_WG, Math.clamp(x, 0, 15), Math.clamp(z, 0, 15));
    }
}
