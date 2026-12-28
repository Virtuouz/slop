package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.data.Shape;
import io.github.virtuouz.slop.biomes.data.Shape.Point;
import io.github.virtuouz.slop.biomes.layer.Landforms;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Layers;
import io.github.virtuouz.slop.biomes.layer.Site;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import io.github.virtuouz.slop.biomes.review.Search;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.zip.CRC32;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** The same Overworld with and without landforms. Nothing here uses the flat test world's map. */
public final class ShapeGameTest implements FabricGameTest {
    private static final long SEED = 380;
    private static final LevelHeightAccessor HEIGHTS = LevelHeightAccessor.create(-64, 384);
    private static final Heightmap.Types SURFACE = Heightmap.Types.WORLD_SURFACE_WG;

    private static final Shape CRATER =
            new Shape(
                    List.of(
                            new Point(0, -14),
                            new Point(24, -14),
                            new Point(48, 14),
                            new Point(80, 0)),
                    0,
                    1);
    private static final Shape PLATEAU =
            new Shape(List.of(new Point(0, 24), new Point(50, 24), new Point(75, 0)), 0, 1);
    private static final Shape CANYON =
            new Shape(List.of(new Point(0, -24), new Point(16, -24), new Point(34, 0)), 0, 3);

    private record World(
            Registry<Biome> biomes,
            NoiseBasedChunkGenerator generator,
            RandomState plain,
            RandomState shaped,
            Layer layer,
            StructureManager structures) {
        private ProtoChunk fill(ChunkPos pos, RandomState state) {
            return GroundGameTest.land(generator, state, structures, biomes, HEIGHTS, pos);
        }

        private int height(RandomState state, int x, int z) {
            return generator.getFirstFreeHeight(x, z, SURFACE, HEIGHTS, state);
        }

        private Landforms landforms() {
            return Terrain.of(shaped).landforms();
        }

        private Site nearest() {
            return landforms().near(0, 0, 12_000).stream()
                    .min(Comparator.comparingDouble(site -> Math.hypot(site.x(), site.z())))
                    .orElseThrow();
        }
    }

    private static World world(GameTestHelper helper, Holder<Biome> land, long seed) {
        RegistryAccess access = helper.getLevel().registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        MultiNoiseBiomeSource source =
                MultiNoiseBiomeSource.createFromPreset(
                        access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                                .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        Holder<NoiseGeneratorSettings> settings =
                access.registryOrThrow(Registries.NOISE_SETTINGS)
                        .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(source, settings);
        RandomState plain =
                RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), seed);
        RandomState shaped =
                RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), seed);
        Layer layer =
                LayerMaker.make(
                        biomes,
                        List.of(land),
                        new LayerMaker.Dimension(
                                Level.OVERWORLD, source, plain.sampler(), seed, 1, 320),
                        Settings.DEFAULTS);
        Terrain.install(layer, settings, shaped);
        Layers.attach(generator, shaped, layer);
        helper.assertTrue(Terrain.of(shaped) != null, "No landforms on normal Overworld noise");
        helper.assertTrue(Terrain.of(plain) == null, "Changed the control");
        return new World(
                biomes,
                generator,
                plain,
                shaped,
                layer,
                new GroundGameTest.NoStructures(helper.getLevel()));
    }

    private static Holder<Biome> moor(GameTestHelper helper) {
        return helper.getLevel()
                .registryAccess()
                .registryOrThrow(Registries.BIOME)
                .getHolder(
                        ResourceLocation.fromNamespaceAndPath("slop_biomes_example", "grey_moor"))
                .orElseThrow();
    }

    /** The moor with another shape. */
    private static Holder<Biome> shaped(GameTestHelper helper, Shape shape) {
        Holder<Biome> moor = moor(helper);
        OwnBiome own = OwnBiome.of(moor.value()).orElseThrow();
        Biome biome =
                new Biome.BiomeBuilder()
                        .hasPrecipitation(true)
                        .temperature(0.5F)
                        .downfall(0.5F)
                        .specialEffects(moor.value().getSpecialEffects())
                        .mobSpawnSettings(moor.value().getMobSettings())
                        .generationSettings(moor.value().getGenerationSettings())
                        .build();
        new OwnBiome(
                        own.id(),
                        true,
                        own.ground(),
                        shape,
                        own.places(),
                        own.location(),
                        own.atmosphere(),
                        List.of())
                .attach(biome);
        return Holder.direct(biome);
    }

    /** How far the ground there is above what is around the landform, typically. */
    private static double height(World world, Site site, double along, double aside) {
        double x = site.x() + along * Math.cos(site.turn()) - aside * Math.sin(site.turn());
        double z = site.z() + along * Math.sin(site.turn()) + aside * Math.cos(site.turn());
        // Caves may open anywhere, so one column says little.
        int[] heights = new int[9];
        for (int i = 0; i < 9; i++) {
            heights[i] =
                    world.height(world.shaped, (int) x + i % 3 * 4 - 4, (int) z + i / 3 * 4 - 4);
        }
        Arrays.sort(heights);
        return heights[4] - site.level();
    }

    private static void about(GameTestHelper helper, String what, double is, double wanted) {
        helper.assertTrue(
                Math.abs(is - wanted) <= 6, what + " is at " + is + " instead of " + wanted);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void allFourLandforms(GameTestHelper helper) {
        World basin = world(helper, moor(helper), SEED);
        about(helper, "Basin", height(basin, basin.nearest(), 0, 0), -28);
        World crater = world(helper, shaped(helper, CRATER), SEED);
        Site site = crater.nearest();
        about(helper, "Crater", height(crater, site, 0, 0), -14);
        double rim = -99;
        for (int at = 36; at < 60; at += 4) {
            rim = Math.max(rim, height(crater, site, at * site.scale(), 0));
        }
        about(helper, "Rim", rim, 14);
        World plateau = world(helper, shaped(helper, PLATEAU), SEED);
        about(helper, "Plateau", height(plateau, plateau.nearest(), 0, 0), 24);
        World canyon = world(helper, shaped(helper, CANYON), SEED);
        site = canyon.nearest();
        about(helper, "Canyon", height(canyon, site, 0, 0), -24);
        double far = 45 * site.scale();
        double end = height(canyon, site, far, 0);
        helper.assertTrue(end < -12, "The canyon isn't long: " + end);
        int x = (int) (site.x() - far * Math.sin(site.turn()));
        int z = (int) (site.z() + far * Math.cos(site.turn()));
        helper.assertTrue(canyon.landforms().shift(x, z) == 0, "The canyon is too wide");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void bordersAndOrder(GameTestHelper helper) {
        Holder<Biome> moor = moor(helper);
        World world = world(helper, moor, SEED);
        Site site = world.nearest();
        List<ProtoChunk> chunks = new ArrayList<>();
        CRC32 fingerprint = new CRC32();
        int changed = 0;
        int chunkX = (int) site.x() >> 4;
        int chunkZ = (int) site.z() >> 4;
        for (int i = 0; i <= 14; i++) {
            // Out to the south, and along the edge.
            ChunkPos pos =
                    i <= 11
                            ? new ChunkPos(chunkX, chunkZ + i)
                            : new ChunkPos(chunkX + 10, chunkZ + (i - 13) * 4);
            int x = pos.getMinBlockX() + 5;
            int z = pos.getMinBlockZ() + 9;
            // Ask as jigsaw pieces do, before generation.
            int height = world.height(world.shaped, x, z);
            NoiseColumn column = world.generator.getBaseColumn(x, z, HEIGHTS, world.shaped);
            ProtoChunk chunk = world.fill(pos, world.shaped);
            chunks.add(chunk);
            helper.assertTrue(
                    height == chunk.getHeight(SURFACE, x, z) + 1,
                    "Structure height differs at " + x + " " + z);
            for (int y = -64; y < 320; y++) {
                BlockPos at = new BlockPos(x, y, z);
                helper.assertTrue(
                        column.getBlock(y) == chunk.getBlockState(at), "Column differs at " + at);
            }
            changed += compare(helper, world, chunk, fingerprint);
        }
        helper.assertTrue(changed > 10_000, "Only " + changed + " blocks moved");
        // The other way round, with nothing remembered.
        World restart = world(helper, moor, SEED);
        for (ProtoChunk before : chunks.reversed()) {
            ProtoChunk after = restart.fill(before.getPos(), restart.shaped);
            for (BlockPos pos : blocks(before.getPos())) {
                if (before.getBlockState(pos) != after.getBlockState(pos)) {
                    helper.fail("Order or fresh state changed " + pos);
                }
            }
        }
        SlopBiomes.LOGGER.info(
                "Landform seed {} at {} CRC32 {}", SEED, site, fingerprint.getValue());
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void dryAndWalkable(GameTestHelper helper) {
        for (long seed = 1; seed <= 6; seed++) {
            World world = world(helper, moor(helper), seed);
            Site site = world.nearest();
            SlopBiomes.LOGGER.info(
                    "Basins of seed {}: {}", seed, world.landforms().near(0, 0, 8000));
            int reach = ((int) site.reach() >> 4) + 2;
            int[][] heights = new int[(2 * reach + 1) * 16][(2 * reach + 1) * 16];
            for (int i = 0; i <= 2 * reach; i++) {
                for (int j = 0; j <= 2 * reach; j++) {
                    ChunkPos pos =
                            new ChunkPos(
                                    ((int) site.x() >> 4) + i - reach,
                                    ((int) site.z() >> 4) + j - reach);
                    ProtoChunk chunk = world.fill(pos, world.shaped);
                    if ((i + j & 3) == 0) {
                        assertDry(helper, world.landforms(), chunk, seed);
                    }
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            heights[i * 16 + x][j * 16 + z] = chunk.getHeight(SURFACE, x, z);
                        }
                    }
                }
            }
            double rim = site.shape().radius() * site.scale();
            boolean[] ways = waysOut(heights, rim);
            for (int i = 0; i < 8; i++) {
                helper.assertTrue(
                        ways[i], "No way out, seed " + seed + ", side " + i);
            }
        }
        helper.succeed();
    }

    /** To which of eight sides one can walk from the middle to the rim, never up two blocks. */
    private static boolean[] waysOut(int[][] heights, double rim) {
        int middle = heights.length / 2;
        boolean[][] seen = new boolean[heights.length][heights.length];
        Deque<Search.Point> open = new ArrayDeque<>();
        // Not only from one block, as there may be a hole.
        for (int x = middle - 12; x <= middle + 12; x += 4) {
            for (int z = middle - 12; z <= middle + 12; z += 4) {
                open.add(new Search.Point(x, z));
            }
        }
        boolean[] ways = new boolean[8];
        while (!open.isEmpty()) {
            Search.Point at = open.poll();
            if (Math.hypot(at.x() - middle, at.z() - middle) > rim) {
                double turn = Math.atan2(at.z() - middle, at.x() - middle) / Math.PI + 1;
                ways[(int) (turn * 4) & 7] = true;
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int x = at.x() + side.getStepX();
                int z = at.z() + side.getStepZ();
                if (!seen[x][z] && heights[x][z] - heights[at.x()][at.z()] <= 1) {
                    seen[x][z] = true;
                    open.add(new Search.Point(x, z));
                }
            }
        }
        return ways;
    }

    private static void assertDry(
            GameTestHelper helper, Landforms landforms, ProtoChunk chunk, long seed) {
        for (BlockPos pos : blocks(chunk.getPos())) {
            if (pos.getY() < -53 || chunk.getFluidState(pos).isEmpty()) {
                continue;
            }
            boolean near = landforms.dry(pos.getX(), pos.getY(), pos.getZ());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                near |=
                        landforms.dry(
                                pos.getX() + side.getStepX(),
                                pos.getY(),
                                pos.getZ() + side.getStepZ());
            }
            helper.assertTrue(!near, "Water in or beside a basin, seed " + seed + " at " + pos);
        }
    }

    /** Counts what differs from the game's land, which has to be in ours. */
    private static int compare(
            GameTestHelper helper, World world, ProtoChunk chunk, CRC32 fingerprint) {
        ProtoChunk control = world.fill(chunk.getPos(), world.plain);
        BiomeManager manager =
                new BiomeManager(
                        (x, y, z) ->
                                world.generator
                                        .getBiomeSource()
                                        .getNoiseBiome(x, y, z, world.shaped.sampler()),
                        BiomeManager.obfuscateSeed(SEED));
        int changed = 0;
        for (BlockPos pos : blocks(chunk.getPos())) {
            BlockState now = chunk.getBlockState(pos);
            int id = Block.getId(now);
            fingerprint.update(id);
            fingerprint.update(id >>> 8);
            fingerprint.update(id >>> 16);
            fingerprint.update(id >>> 24);
            if (now != control.getBlockState(pos)) {
                changed++;
                helper.assertTrue(
                        OwnBiome.of(manager.getBiome(pos.atY(100)).value()).isPresent(),
                        "Other land changed at " + pos);
            }
        }
        return changed;
    }

    private static Iterable<BlockPos> blocks(ChunkPos pos) {
        return BlockPos.betweenClosed(
                pos.getMinBlockX(),
                -64,
                pos.getMinBlockZ(),
                pos.getMaxBlockX(),
                319,
                pos.getMaxBlockZ());
    }
}
