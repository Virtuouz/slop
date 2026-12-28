package io.github.virtuouz.slop.biomes.world;

import io.github.virtuouz.slop.biomes.data.Ground.Face;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.jetbrains.annotations.Nullable;

/**
 * Chooses the block for each piece of stone of one chunk. The game goes through each column from
 * the top down, and every stretch of stone without a gap is a run with a floor and an underside.
 *
 * <p>It is asked for every block, so it asks cheap questions first and remembers what holds for the
 * whole column or run.
 */
final class GroundLayer implements SurfaceRules.SurfaceRule {
    /** A drop of so many blocks over two is a cliff, as for the game. */
    private static final int STEEP = 4;

    /** The thickness of a cliff's blocks where the land beside it is hardly lower. */
    private static final int CLIFF = 5;

    /** How the depth of the game's own ground is on average. */
    private static final int USUAL_DEPTH = 3;

    private static final Face[] FACES = Face.values();

    private final SurfaceRules.SurfaceRule dimension;
    private final SurfaceRules.Context context;
    private final ChunkAccess chunk;
    private final GroundNoise noise;
    private final @Nullable Terrain terrain;
    private final BlockState stone;
    private final Block fluid;
    private final int sea;
    private final boolean carving;

    /**
     * The Nether, the End and worlds of islands don't say where their surface is. There every floor
     * is one. Elsewhere the floors of caves stay stone.
     */
    private final boolean cavesApart;

    // The column
    private int columnX = Integer.MAX_VALUE;
    private int columnZ;
    private boolean waves;
    private int heightWave;
    private int bandWave;

    /** How far down the land beside is, or -1 if this isn't a cliff. */
    private int drop;

    private boolean dropKnown;
    private final GroundBlocks[] patchedFor = new GroundBlocks[FACES.length];
    private final GroundBlocks.Patch[] patched = new GroundBlocks.Patch[FACES.length];

    // The run
    private int floor;

    /** The ground of the biome there. */
    private @Nullable GroundBlocks own;

    /** The ground that is laid, which near a border can be the one beside. */
    private @Nullable GroundBlocks ground;

    /** The biome beside if that isn't ours, and null where our ground is laid. */
    private @Nullable Holder<Biome> beside;

    private boolean cave;

    GroundLayer(
            SurfaceRules.SurfaceRule dimension,
            SurfaceRules.Context context,
            NoiseGeneratorSettings settings,
            boolean carving) {
        this.dimension = dimension;
        this.context = context;
        this.carving = carving;
        chunk = context.chunk;
        noise = GroundNoise.of(context.randomState);
        terrain = Terrain.of(context.randomState);
        stone = settings.defaultBlock();
        fluid = settings.defaultFluid().getBlock();
        sea = settings.seaLevel();
        cavesApart = context.randomState.router().initialDensityWithoutJaggedness().maxValue() > 0;
    }

    @Override
    public @Nullable BlockState tryApply(int x, int y, int z) {
        BlockState usual = dimension.tryApply(x, y, z);
        if (x != columnX || z != columnZ) {
            columnX = x;
            columnZ = z;
            waves = false;
            dropKnown = false;
            Arrays.fill(patchedFor, null);
            floor = Integer.MIN_VALUE;
        }
        int top = y + context.stoneDepthAbove - 1;
        if (top != floor) {
            floor = top;
            if (cavesApart) {
                int surface = context.getMinSurfaceLevel();
                cave = top < (terrain == null ? surface : terrain.surface(x, surface, z));
            }
            // What is below the sea in caves is never ours, so nobody has to ask for its biome.
            own = cave && top < sea ? null : OwnBiome.groundOf(context.biome.get().value());
            ground = null;
            beside = null;
            if (own != null) {
                Holder<Biome> near = near(x, y, z);
                if (near.is(LayerMaker.STAYS)) {
                    // Rivers and beaches are winding by themselves, and our shores end at them.
                    ground = own;
                } else {
                    ground = OwnBiome.groundOf(near.value());
                    beside = ground == null && OwnBiome.of(near.value()).isEmpty() ? near : null;
                }
            }
        }
        if (beside != null && OwnBiome.groundOf(context.biome.get().value()) == own) {
            Holder<Biome> other = beside;
            context.biome = () -> other;
            context.lastUpdateY++;
            return dimension.tryApply(x, y, z);
        }
        if (ground == null || usual != null && usual.is(Blocks.BEDROCK) || !reaches(y)) {
            return usual;
        }
        BlockState ours = block(x, y, z, usual);
        // The biome is asked last, as it costs the most. It can be another one down here.
        if (ours == null || OwnBiome.groundOf(context.biome.get().value()) != own) {
            return usual;
        }
        boolean open = !carving && context.stoneDepthBelow <= 1;
        if (open && Support.falls(ours)) {
            return Support.solid(ours).orElse(usual);
        }
        return Support.lives(ours) && (context.stoneDepthAbove > 1 || underFluid()) ? usual : ours;
    }

    /**
     * The biome some blocks away, in bays and tongues. Following it keeps our ground from ending in
     * a long straight line, which the edges of areas and the End's steps of 16 blocks can be. Only
     * our side changes: there the game's rules lay what they would lay beside.
     */
    private Holder<Biome> near(int x, int y, int z) {
        // Not farther than the next chunk, whose biomes are known by now.
        double far = 9 + noise.grain(x, z, 2) * 2;
        double east = Math.clamp(noise.at(x / 13.0, z / 13.0 + 9000) * 1.5, -1, 1) * far;
        double south = Math.clamp(noise.at(x / 13.0 + 9000, z / 13.0) * 1.5, -1, 1) * far;
        return context.biomeGetter.apply(BlockPos.containing(x + east, y, z + south));
    }

    private boolean reaches(int y) {
        return !cave && context.stoneDepthAbove <= Math.max(1, ground.deepest)
                || ground.rocky && (!cavesApart || y >= sea)
                || !cavesApart && context.stoneDepthBelow <= ground.hanging;
    }

    private @Nullable BlockState block(int x, int y, int z, @Nullable BlockState usual) {
        int depth = context.stoneDepthAbove;
        boolean dimensions = !cave;
        if (!cave) {
            GroundBlocks here = ground.at(floor + heightWave(x, z));
            GroundBlocks.Layers layers = null;
            BlockState block = null;
            Face face = Face.TOP;
            if (underFluid()) {
                face = Face.UNDER_WATER;
                layers = here.underWater;
            } else if (here.cliff != null && drop() >= 0) {
                face = Face.CLIFF;
                if (depth <= Math.max(CLIFF, drop + 1)) {
                    block = here.cliff.band(y + bandWave);
                }
            } else if (here.shore != null && floor >= sea - 1 && floor <= sea + more() / 2) {
                layers = here.shore;
            } else if (depth == 1) {
                block = here.top;
            } else if (here.below != null) {
                block = here.below.at(depth - 1, more());
                dimensions = false;
            }
            if (layers != null) {
                block = layers.at(depth, more());
            }
            dimensions &= layers == null && face != Face.CLIFF;
            GroundBlocks.Patch patch = patch(here, face, depth, x, z);
            if (patch != null && fits(patch.block(), x, y, z)) {
                return patch.block();
            }
            if (block != null || depth == 1) {
                return block;
            }
        }
        if (cavesApart) {
            return y < sea ? null : rock(x, y, z, usual, dimensions);
        }
        int bottom = y - context.stoneDepthBelow + 1;
        GroundBlocks here = ground.at(bottom + heightWave(x, z));
        GroundBlocks.Patch patch = patch(here, Face.UNDERSIDE, context.stoneDepthBelow, x, z);
        if (patch != null && fits(patch.block(), x, y, z)) {
            return patch.block();
        }
        BlockState under =
                here.underside == null ? null : here.underside.at(context.stoneDepthBelow, more());
        return under != null ? under : rock(x, y, z, usual, dimensions);
    }

    /**
     * @param dimensions whether the dimension's own ground is above, whose layers stay
     */
    private @Nullable BlockState rock(
            int x, int y, int z, @Nullable BlockState usual, boolean dimensions) {
        GroundBlocks.Layers rock = ground.at(y + heightWave(x, z)).rock;
        return rock == null || dimensions && usual != null && usual != stone
                ? null
                : rock.band(y + bandWave);
    }

    private @Nullable GroundBlocks.Patch patch(
            GroundBlocks here, Face face, int depth, int x, int z) {
        int i = face.ordinal();
        if (patchedFor[i] != here) {
            patchedFor[i] = here;
            patched[i] = null;
            for (GroundBlocks.Placed placed : here.patches(face)) {
                if (placed.covers(noise, x, z)) {
                    patched[i] = placed.patch;
                    break;
                }
            }
        }
        return patched[i] != null && depth <= patched[i].depth() ? patched[i] : null;
    }

    /**
     * Water and lava only lie level with the dimension's sea of the same. There land that is lower
     * is under the sea already, so they can't run out, also not into the next chunk, which nobody
     * can ask yet.
     */
    private boolean fits(BlockState block, int x, int y, int z) {
        if (block.getFluidState().isEmpty()) {
            return true;
        }
        return block.is(fluid)
                && y == sea - 1
                && context.stoneDepthAbove == 1
                && context.stoneDepthBelow > 1
                && !underFluid()
                && closed(x - 1, y, z)
                && closed(x + 1, y, z)
                && closed(x, y, z - 1)
                && closed(x, y, z + 1);
    }

    private boolean closed(int x, int y, int z) {
        return x >> 4 != chunk.getPos().x
                || z >> 4 != chunk.getPos().z
                || !chunk.getBlockState(new BlockPos(x, y, z)).isAir();
    }

    private boolean underFluid() {
        // The water's height is that of the first block above it.
        return context.waterHeight != Integer.MIN_VALUE && floor < context.waterHeight - 1;
    }

    /** By how much the ground is thicker here, as uneven as the game's own. */
    private int more() {
        return Math.clamp(context.surfaceDepth - USUAL_DEPTH, -USUAL_DEPTH, USUAL_DEPTH);
    }

    /** Lets heights begin in tongues and loose blocks instead of along a line. */
    private int heightWave(int x, int z) {
        if (!waves) {
            waves = true;
            heightWave =
                    (int)
                            Math.round(
                                    noise.at(x / 24.0, z / 24.0) * 6
                                            + noise.grain(x, z, 1) * 3
                                            - 1.5);
            bandWave = (int) Math.round(noise.at(x / 90.0 + 5000, z / 90.0) * 4);
        }
        return heightWave;
    }

    private int drop() {
        if (!dropKnown) {
            dropKnown = true;
            int x = columnX & 15;
            int z = columnZ & 15;
            int here = height(x, z);
            int west = height(x - 1, z);
            int east = height(x + 1, z);
            int north = height(x, z - 1);
            int south = height(x, z + 1);
            // Neighboring chunks may not be there yet. At the edge the land goes on as it came.
            west = x == 0 ? 2 * here - east : west;
            east = x == 15 ? 2 * here - west : east;
            north = z == 0 ? 2 * here - south : north;
            south = z == 15 ? 2 * here - north : south;
            drop =
                    Math.abs(west - east) >= STEEP || Math.abs(north - south) >= STEEP
                            ? Math.max(
                                    0,
                                    here - Math.min(Math.min(west, east), Math.min(north, south)))
                            : -1;
        }
        return drop;
    }

    private int height(int x, int z) {
        return x < 0 || x > 15 || z < 0 || z > 15
                ? 0
                : chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
    }
}
