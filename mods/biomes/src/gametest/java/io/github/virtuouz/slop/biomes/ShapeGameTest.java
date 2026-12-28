package io.github.virtuouz.slop.biomes;

import com.mojang.datafixers.util.Pair;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Layers;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import io.github.virtuouz.slop.biomes.review.Nearest;
import io.github.virtuouz.slop.biomes.review.Search;
import io.github.virtuouz.slop.biomes.review.Spots;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The same Overworld with and without the two offsets. Nothing here uses the flat test world's map.
 */
public final class ShapeGameTest implements FabricGameTest {
    private static final long SEED = 380;
    private static final LevelHeightAccessor HEIGHTS = LevelHeightAccessor.create(-64, 384);
    private static final Heightmap.Types SURFACE = Heightmap.Types.WORLD_SURFACE_WG;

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

        private boolean farFromLand(int x, int z) {
            for (int i = -32; i <= 48; i += 16) {
                for (int j = -32; j <= 48; j += 16) {
                    if (!at(x + i, z + j).is(BiomeTags.IS_OCEAN)) {
                        return false;
                    }
                }
            }
            return true;
        }

        private Holder<Biome> at(int x, int z) {
            return layer.at(x >> 2, 20, z >> 2, layer.usual(x >> 2, 20, z >> 2));
        }
    }

    private static World world(GameTestHelper helper) {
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
                RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), SEED);
        RandomState shaped =
                RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), SEED);
        Layer layer =
                LayerMaker.make(
                        biomes,
                        List.of(example(biomes, "grey_wood"), example(biomes, "grey_moor")),
                        new LayerMaker.Dimension(
                                Level.OVERWORLD, source, plain.sampler(), SEED, 1, 320),
                        Settings.DEFAULTS);
        Terrain.install(layer, settings, shaped);
        Layers.attach(generator, shaped, layer);
        helper.assertTrue(Terrain.of(shaped) != null, "No raise on normal Overworld noise");
        helper.assertTrue(Terrain.of(plain) == null, "Changed the control");
        return new World(
                biomes,
                generator,
                plain,
                shaped,
                layer,
                new GroundGameTest.NoStructures(helper.getLevel()));
    }

    private static Holder<Biome> example(Registry<Biome> biomes, String name) {
        return biomes.getHolder(ResourceLocation.fromNamespaceAndPath("slop_biomes_example", name))
                .orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void raisedAndSunk(GameTestHelper helper) {
        World world = world(helper);
        List<Search.Point> points = new ArrayList<>();
        helper.assertTrue(world.layer.biomes().size() == 2, "Need both examples");
        for (Holder<Biome> biome : world.layer.biomes()) {
            OwnBiome own = OwnBiome.of(biome.value()).orElseThrow();
            boolean wood = own.id().getPath().equals("grey_wood");
            helper.assertTrue(own.raise() == (wood ? 8 : -8), "Wrong raise for " + own.id());
            findLand(helper, world, biome, own, points);
        }
        Search.Point river =
                Search.nearest(
                        (x, z) -> world.at(x, z).is(BiomeTags.IS_RIVER),
                        0,
                        0,
                        4096,
                        16,
                        () -> true);
        helper.assertTrue(river != null, "No river");
        points.add(river);
        Search.Point far =
                Search.nearest(world::farFromLand, -100_000, 100_000, 8192, 64, () -> true);
        helper.assertTrue(far != null, "No distant ocean");
        points.add(far);

        List<ProtoChunk> chunks = new ArrayList<>();
        CRC32 fingerprint = new CRC32();
        for (Search.Point point : points) {
            ChunkPos pos = new ChunkPos(point.x() >> 4, point.z() >> 4);
            // Ask as jigsaw pieces do, before generation.
            int height = world.height(world.shaped, point.x(), point.z());
            NoiseColumn column =
                    world.generator.getBaseColumn(point.x(), point.z(), HEIGHTS, world.shaped);
            ProtoChunk chunk = world.fill(pos, world.shaped);
            chunks.add(chunk);
            helper.assertTrue(
                    height == chunk.getHeight(SURFACE, point.x(), point.z()) + 1,
                    "Structure height differs at " + point);
            for (int y = -64; y < 320; y++) {
                BlockPos at = new BlockPos(point.x(), y, point.z());
                helper.assertTrue(
                        column.getBlock(y) == chunk.getBlockState(at), "Column differs at " + at);
            }
            compare(helper, world, chunk, point == far, fingerprint);
        }
        World restart = world(helper);
        for (ProtoChunk before : chunks.reversed()) {
            ProtoChunk after = restart.fill(before.getPos(), restart.shaped);
            for (BlockPos pos : blocks(before.getPos())) {
                if (before.getBlockState(pos) != after.getBlockState(pos)) {
                    helper.fail("Order or fresh state changed " + pos);
                }
            }
        }
        SlopBiomes.LOGGER.info(
                "Shape trial seed {} at {} CRC32 {}", SEED, points, fingerprint.getValue());
        helper.succeed();
    }

    private static void findLand(
            GameTestHelper helper,
            World world,
            Holder<Biome> biome,
            OwnBiome own,
            List<Search.Point> points) {
        var spot = own.location().dimensions().get("minecraft:overworld");
        for (int from : new int[] {0, 10_000, -10_000}) {
            Nearest.Found found =
                    Nearest.find(world.layer, biome, spot, from, 0, 16_384, () -> true);
            if (found == null || world.at(found.x(), found.z()) != biome) {
                continue;
            }
            Spots.Land land =
                    Spots.of(
                            (x, z) -> world.at(x, z) == biome,
                            new Search.Point(found.x(), found.z()));
            Search.Point middle = land.middle();
            Terrain terrain = Terrain.of(world.shaped);
            // A low shore can stay unchanged even in the middle of the land.
            Search.Point moved =
                    Search.nearest(
                            (x, z) -> {
                                if ((terrain.surface(x, 88, z) - 88) * own.raise() <= 0) {
                                    return false;
                                }
                                int plain = world.height(world.plain, x, z);
                                return (world.height(world.shaped, x, z) - plain) * own.raise() > 0;
                            },
                            middle.x(),
                            middle.z(),
                            96,
                            16,
                            () -> true);
            if (moved != null && land.edge() != null) {
                points.add(moved);
                points.add(land.edge());
                return;
            }
        }
        helper.fail("No change in height for " + own.id());
    }

    /** Grey Wood west of a river, and an ordinary data pack biome on the far bank. */
    private static final class Banks implements DensityFunction.SimpleFunction {
        @Override
        public double compute(FunctionContext context) {
            int x = context.blockX();
            if (x == -100 && context.blockY() == 92) {
                return 1;
            }
            return x < 0 ? -1 : x < 16 ? 0 : 1;
        }

        @Override
        public double minValue() {
            return -1;
        }

        @Override
        public double maxValue() {
            return 1;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            throw new UnsupportedOperationException();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void riverAndOtherLand(GameTestHelper helper) {
        World world = world(helper);
        Holder<Biome> other =
                world.biomes
                        .getHolder(ResourceLocation.parse("slop_biomes_test:ordinary"))
                        .orElseThrow();
        Holder<Biome> river = world.biomes.getHolderOrThrow(Biomes.RIVER);
        Holder<Biome> forest = world.biomes.getHolderOrThrow(Biomes.FOREST);
        MultiNoiseBiomeSource source =
                MultiNoiseBiomeSource.createFromList(
                        new Climate.ParameterList<>(
                                List.of(
                                        Pair.of(Climate.parameters(-1, 0, 0, 0, 0, 0, 0), forest),
                                        Pair.of(Climate.parameters(0, 0, 0, 0, 0, 0, 0), river),
                                        Pair.of(Climate.parameters(1, 0, 0, 0, 0, 0, 0), other))));
        DensityFunction zero = DensityFunctions.zero();
        Climate.Sampler climate =
                new Climate.Sampler(new Banks(), zero, zero, zero, zero, zero, List.of());
        Layer layer =
                LayerMaker.make(
                        world.biomes,
                        List.of(example(world.biomes, "grey_wood")),
                        new LayerMaker.Dimension(Level.OVERWORLD, source, climate, SEED, 1, 320),
                        new Settings(true, 10, List.of(), new Settings.Limits(1, 0), Map.of()));
        RandomState state =
                RandomState.create(
                        world.generator.generatorSettings().value(),
                        helper.getLevel().registryAccess().lookupOrThrow(Registries.NOISE),
                        SEED);
        Terrain.install(layer, world.generator.generatorSettings(), state);
        Terrain terrain = Terrain.of(state);
        helper.assertTrue(terrain.surface(-36, 88, 0) == 96, "No full height");
        helper.assertTrue(terrain.surface(-24, 88, 0) == 92, "No half height");
        helper.assertTrue(terrain.surface(-12, 88, 0) == 88, "No buffer");
        helper.assertTrue(terrain.surface(-100, 88, 0) == 88, "Missed a foreign layer");
        helper.assertTrue(terrain.surface(-36, 64, 0) == 64, "Raised the river level");
        helper.assertTrue(terrain.surface(-36, 72, 0) == 76, "Missing fade above the sea");
        for (int x : new int[] {0, 16}) {
            ChunkPos pos = new ChunkPos(x >> 4, 0);
            ProtoChunk usual = world.fill(pos, world.plain);
            ProtoChunk now = world.fill(pos, state);
            for (BlockPos at : blocks(pos)) {
                if (usual.getBlockState(at) != now.getBlockState(at)) {
                    helper.fail("Changed a river or the other bank at " + at);
                }
            }
        }
        helper.succeed();
    }

    private static void compare(
            GameTestHelper helper, World world, ProtoChunk chunk, boolean far, CRC32 fingerprint) {
        ProtoChunk control = world.fill(chunk.getPos(), world.plain);
        BiomeManager manager =
                new BiomeManager(
                        (x, y, z) ->
                                world.generator
                                        .getBiomeSource()
                                        .getNoiseBiome(x, y, z, world.shaped.sampler()),
                        BiomeManager.obfuscateSeed(SEED));
        for (BlockPos pos : blocks(chunk.getPos())) {
            BlockState now = chunk.getBlockState(pos);
            BlockState old = control.getBlockState(pos);
            int id = Block.getId(now);
            fingerprint.update(id);
            fingerprint.update(id >>> 8);
            fingerprint.update(id >>> 16);
            fingerprint.update(id >>> 24);
            if (now != old) {
                helper.assertTrue(!far, "Distant land changed at " + pos);
                helper.assertTrue(pos.getY() > 64 && pos.getY() < 144, "Out of band at " + pos);
                helper.assertTrue(
                        now.getFluidState() == old.getFluidState(), "Water changed at " + pos);
                helper.assertTrue(
                        OwnBiome.of(manager.getBiome(pos).value()).isPresent(),
                        "Other land changed at " + pos);
            }
        }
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
