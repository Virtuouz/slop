package io.github.virtuouz.slop.biomes;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import io.github.virtuouz.slop.biomes.world.Support;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Chunks of ordinary land, half in one of our biomes and half in one of the game's. Each is made
 * twice, with our ground and with the game's rules alone.
 */
public final class GroundGameTest implements FabricGameTest {
    private static final long SEED = 383;
    private static final int CHUNKS = 12;
    private static final int APART = 40;

    @GameTest(template = EMPTY_STRUCTURE)
    public void overworld(GameTestHelper helper) {
        Counts counts =
                compare(
                        helper,
                        "slop_biomes_example:grey_wood",
                        Biomes.PLAINS,
                        NoiseGeneratorSettings.OVERWORLD,
                        -64,
                        384);
        counts.has(Blocks.PODZOL, Blocks.TUFF, Blocks.GRAVEL, Blocks.MOSS_BLOCK);
        // Where the game would have put grass, and so not on the floors of caves.
        helper.assertTrue(
                counts.replaced(Blocks.PODZOL).equals(Set.of(Blocks.GRASS_BLOCK)),
                "Podzol instead of " + counts.replaced(Blocks.PODZOL));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nether(GameTestHelper helper) {
        Counts counts =
                compare(
                        helper,
                        "slop_biomes_test:ash",
                        Biomes.NETHER_WASTES,
                        NoiseGeneratorSettings.NETHER,
                        0,
                        128);
        counts.has(
                Blocks.GRAY_CONCRETE_POWDER,
                Blocks.BASALT,
                Blocks.MAGMA_BLOCK,
                Blocks.BLACKSTONE,
                Blocks.SMOOTH_BASALT,
                Blocks.GRAVEL);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void end(GameTestHelper helper) {
        Counts counts =
                compare(
                        helper,
                        "slop_biomes_test:isles",
                        Biomes.THE_END,
                        NoiseGeneratorSettings.END,
                        0,
                        128);
        counts.has(
                Blocks.PURPUR_BLOCK,
                Blocks.OBSIDIAN,
                Blocks.END_STONE_BRICKS,
                Blocks.PURPLE_TERRACOTTA,
                Blocks.CRYING_OBSIDIAN,
                Blocks.WHITE_CONCRETE_POWDER);
        helper.succeed();
    }

    /** Pools, shores, bands and what is different higher up, in a land beside swamps. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void waterAndHeights(GameTestHelper helper) {
        Counts counts =
                compare(
                        helper,
                        "slop_biomes_test:mire",
                        Biomes.SWAMP,
                        NoiseGeneratorSettings.OVERWORLD,
                        -64,
                        384);
        counts.has(
                Blocks.WATER,
                Blocks.MUD,
                Blocks.MOSS_BLOCK,
                Blocks.CLAY,
                Blocks.SAND,
                Blocks.COARSE_DIRT,
                Blocks.TUFF,
                Blocks.CALCITE,
                Blocks.PODZOL);
        helper.succeed();
    }

    /** Another mod's rules come first in the dimension's. Outside our land they stay. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void besideTheRulesOfAnotherMod(GameTestHelper helper) {
        NoiseGeneratorSettings land =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.NOISE_SETTINGS)
                        .getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        NoiseGeneratorSettings changed =
                new NoiseGeneratorSettings(
                        land.noiseSettings(),
                        land.defaultBlock(),
                        land.defaultFluid(),
                        land.noiseRouter(),
                        SurfaceRules.sequence(
                                SurfaceRules.ifTrue(
                                        SurfaceRules.abovePreliminarySurface(),
                                        SurfaceRules.ifTrue(
                                                SurfaceRules.UNDER_FLOOR,
                                                SurfaceRules.state(
                                                        Blocks.RED_WOOL.defaultBlockState()))),
                                land.surfaceRule()),
                        land.spawnTarget(),
                        land.seaLevel(),
                        false,
                        land.isAquifersEnabled(),
                        land.oreVeinsEnabled(),
                        land.useLegacyRandomSource());
        Counts counts =
                compare(
                        helper,
                        "slop_biomes_example:grey_wood",
                        Biomes.PLAINS,
                        Holder.direct(changed),
                        -64,
                        384);
        helper.assertTrue(
                counts.replaced(Blocks.PODZOL).equals(Set.of(Blocks.RED_WOOL)),
                "Podzol instead of " + counts.replaced(Blocks.PODZOL));
        helper.succeed();
    }

    /**
     * The border here is a straight line along x = 64. Our ground follows it in bays, stays on its
     * side, and what lies in the bays is what the land beside has.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void bordersAreNotStraight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RegistryAccess access = level.registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        Holder<Biome> our =
                biomes.getHolder(ResourceLocation.parse("slop_biomes_test:isles")).orElseThrow();
        Stripes source = new Stripes(our, biomes.getHolderOrThrow(Biomes.END_HIGHLANDS), 64);
        Holder<NoiseGeneratorSettings> land =
                access.registryOrThrow(Registries.NOISE_SETTINGS)
                        .getHolderOrThrow(NoiseGeneratorSettings.END);
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(source, land);
        RandomState random =
                RandomState.create(land.value(), access.lookupOrThrow(Registries.NOISE), SEED);
        BiomeManager manager =
                new BiomeManager(
                        (x, y, z) -> source.getNoiseBiome(x, y, z, random.sampler()), SEED);
        LevelHeightAccessor heights = LevelHeightAccessor.create(0, 128);
        Set<Integer> ends = new HashSet<>();
        for (int i = -3; i < 3; i++) {
            ProtoChunk chunk =
                    land(
                            generator,
                            random,
                            new NoStructures(level),
                            biomes,
                            heights,
                            new ChunkPos(3, i));
            generator.buildSurface(
                    chunk,
                    new WorldGenerationContext(generator, heights),
                    random,
                    new NoStructures(level),
                    manager,
                    biomes,
                    Blender.empty());
            for (int z = 0; z < 16; z++) {
                int end = 15;
                while (end >= 0
                        && !chunk.getBlockState(top(chunk, end, z)).is(Blocks.PURPUR_BLOCK)) {
                    end--;
                }
                ends.add(end);
            }
        }
        helper.assertTrue(ends.size() >= 6, "It ends at " + ends);
        helper.succeed();
    }

    private static BlockPos top(ProtoChunk chunk, int x, int z) {
        return chunk.getPos()
                .getBlockAt(x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
    }

    /** What caves are carved under is held up in our land, and stays as it is elsewhere. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingFallsIntoCaves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> our =
                biomes.getHolder(ResourceLocation.parse("slop_biomes_test:mire")).orElseThrow();
        ProtoChunk chunk =
                new ProtoChunk(
                        new ChunkPos(0, 0),
                        UpgradeData.EMPTY,
                        LevelHeightAccessor.create(0, 128),
                        biomes,
                        null);
        CarvingMask carved = new CarvingMask(128, 0);
        BlockPos hole = new BlockPos(5, 40, 5);
        BlockPos gravelHole = new BlockPos(9, 40, 5);
        for (BlockPos at : List.of(hole, gravelHole)) {
            carved.set(at.getX(), at.getY(), at.getZ());
            BlockState block =
                    at == hole
                            ? Blocks.SAND.defaultBlockState()
                            : Blocks.GRAVEL.defaultBlockState();
            chunk.setBlockState(at.above(), block, false);
            chunk.setBlockState(at.above(2), block, false);
        }
        // A pool with a hole beside it, and one without.
        BlockPos pool = new BlockPos(2, 62, 12);
        BlockPos whole = new BlockPos(12, 62, 12);
        BlockState water = Blocks.WATER.defaultBlockState();
        for (BlockPos at : List.of(pool, whole)) {
            chunk.setBlockState(at, water, false);
            chunk.setBlockState(at.below(), Blocks.DIRT.defaultBlockState(), false);
        }
        carved.set(pool.getX() + 1, pool.getY(), pool.getZ());
        NoiseGeneratorSettings settings =
                level.registryAccess()
                        .registryOrThrow(Registries.NOISE_SETTINGS)
                        .getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        Holder<Biome> theirs = biomes.getHolderOrThrow(Biomes.DESERT);
        Support.holdUp(chunk, carved, new BiomeManager((x, y, z) -> theirs, SEED), settings);
        helper.assertTrue(chunk.getBlockState(hole.above()).is(Blocks.SAND), "Not our land");
        Support.holdUp(chunk, carved, new BiomeManager((x, y, z) -> our, SEED), settings);
        helper.assertTrue(chunk.getBlockState(hole.above()).is(Blocks.SANDSTONE), "Sand falls");
        helper.assertTrue(chunk.getBlockState(hole.above(2)).is(Blocks.SAND), "Too much");
        helper.assertTrue(chunk.getBlockState(gravelHole.above()).is(Blocks.STONE), "Gravel falls");
        helper.assertTrue(chunk.getBlockState(pool).is(Blocks.GRASS_BLOCK), "The pool runs out");
        helper.assertTrue(chunk.getBlockState(whole).is(Blocks.WATER), "The other pool is gone");
        helper.assertTrue(
                OwnBiome.laid(Blocks.MOSS_BLOCK.defaultBlockState(), hole, pos -> our)
                        && !OwnBiome.laid(Blocks.MOSS_BLOCK.defaultBlockState(), hole, p -> theirs)
                        && !OwnBiome.laid(Blocks.OAK_LOG.defaultBlockState(), hole, pos -> our),
                "Caves go through our ground there, and through nothing else");
        helper.succeed();
    }

    /** The blocks our ground put there, each with what the game would have. */
    private record Counts(GameTestHelper helper, Map<Block, Set<Block>> changes) {
        private void add(BlockState now, BlockState usual) {
            changes.computeIfAbsent(now.getBlock(), block -> new HashSet<>()).add(usual.getBlock());
        }

        private void has(Block... blocks) {
            for (Block block : blocks) {
                helper.assertTrue(changes.containsKey(block), "No " + block + " in " + changes);
            }
        }

        private Set<Block> replaced(Block block) {
            return changes.get(block);
        }
    }

    private static Counts compare(
            GameTestHelper helper,
            String ours,
            ResourceKey<Biome> theirs,
            ResourceKey<NoiseGeneratorSettings> settings,
            int bottom,
            int height) {
        return compare(
                helper,
                ours,
                theirs,
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.NOISE_SETTINGS)
                        .getHolderOrThrow(settings),
                bottom,
                height);
    }

    private static Counts compare(
            GameTestHelper helper,
            String ours,
            ResourceKey<Biome> theirs,
            Holder<NoiseGeneratorSettings> land,
            int bottom,
            int height) {
        ServerLevel level = helper.getLevel();
        RegistryAccess access = level.registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        Holder<Biome> our = biomes.getHolder(ResourceLocation.parse(ours)).orElseThrow();
        Stripes source = new Stripes(our, biomes.getHolderOrThrow(theirs), 8);
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(source, land);
        RandomState random =
                RandomState.create(land.value(), access.lookupOrThrow(Registries.NOISE), SEED);
        BiomeManager manager =
                new BiomeManager(
                        (x, y, z) -> source.getNoiseBiome(x, y, z, random.sampler()), SEED);
        LevelHeightAccessor heights = LevelHeightAccessor.create(bottom, height);
        StructureManager structures = new NoStructures(level);
        WorldGenerationContext context = new WorldGenerationContext(generator, heights);

        Counts counts = new Counts(helper, new HashMap<>());
        for (int i = 0; i < CHUNKS; i++) {
            // From the first island of the End outward.
            ChunkPos at = new ChunkPos(i * APART / 10, i * APART);
            ProtoChunk with = land(generator, random, structures, biomes, heights, at);
            generator.buildSurface(
                    with, context, random, structures, manager, biomes, Blender.empty());
            ProtoChunk without = land(generator, random, structures, biomes, heights, at);
            random.surfaceSystem()
                    .buildSurface(
                            random,
                            manager,
                            biomes,
                            land.value().useLegacyRandomSource(),
                            context,
                            without,
                            without.getOrCreateNoiseChunk(chunk -> {
                                throw new IllegalStateException("The land has it already");
                            }),
                            land.value().surfaceRule());
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            at.getMinBlockX(),
                            bottom,
                            at.getMinBlockZ(),
                            at.getMaxBlockX(),
                            bottom + height - 1,
                            at.getMaxBlockZ())) {
                BlockState now = with.getBlockState(pos);
                BlockState usual = without.getBlockState(pos);
                if (now != usual) {
                    helper.assertTrue(
                            manager.getBiome(pos).is(our.unwrapKey().orElseThrow()),
                            "Changed outside our biome: " + usual + " to " + now + " at " + pos);
                    helper.assertTrue(
                            !usual.is(Blocks.BEDROCK) && !usual.isAir(),
                            "Changed " + usual + " to " + now + " at " + pos);
                    stays(helper, with, pos, now, land.value().seaLevel());
                    counts.add(now, usual);
                }
            }
        }
        return counts;
    }

    /** Nothing falls, dries up or dies there. */
    private static void stays(
            GameTestHelper helper, ProtoChunk chunk, BlockPos pos, BlockState block, int sea) {
        BlockState under = chunk.getBlockState(pos.below());
        BlockState over = chunk.getBlockState(pos.above());
        if (block.getBlock() instanceof FallingBlock) {
            helper.assertTrue(!under.isAir(), block + " falls at " + pos);
        }
        if (block.is(Blocks.GRASS_BLOCK)) {
            helper.assertTrue(over.isAir(), over + " on grass at " + pos);
        }
        if (!block.getFluidState().isEmpty()) {
            helper.assertTrue(pos.getY() == sea - 1 && !under.isAir(), "Runs out at " + pos);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = pos.relative(side);
                helper.assertTrue(
                        !new ChunkPos(beside).equals(chunk.getPos())
                                || !chunk.getBlockState(beside).isAir(),
                        "Runs out at " + pos);
            }
        }
    }

    private static ProtoChunk land(
            NoiseBasedChunkGenerator generator,
            RandomState random,
            StructureManager structures,
            Registry<Biome> biomes,
            LevelHeightAccessor heights,
            ChunkPos at) {
        ProtoChunk chunk = new ProtoChunk(at, UpgradeData.EMPTY, heights, biomes, null);
        generator.fillFromNoise(Blender.empty(), random, structures, chunk).join();
        return chunk;
    }

    /** Stripes from north to south, ours first. 8 blocks wide, that is the west of each chunk. */
    private static final class Stripes extends BiomeSource {
        private final Holder<Biome> west;
        private final Holder<Biome> east;
        private final int width;

        private Stripes(Holder<Biome> west, Holder<Biome> east, int width) {
            this.west = west;
            this.east = east;
            this.width = width;
        }

        @Override
        protected MapCodec<? extends BiomeSource> codec() {
            throw new UnsupportedOperationException();
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() {
            return Stream.of(west, east);
        }

        @Override
        public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
            return Math.floorMod(QuartPos.toBlock(x), 2 * width) < width ? west : east;
        }
    }

    private static final class NoStructures extends StructureManager {
        private NoStructures(ServerLevel level) {
            super(level, new WorldOptions(SEED, false, false), null);
        }

        @Override
        public List<StructureStart> startsForStructure(
                ChunkPos pos, Predicate<Structure> structures) {
            return List.of();
        }
    }
}
