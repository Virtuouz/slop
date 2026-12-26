package io.github.virtuouz.slop.biomes;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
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
        counts.has(Blocks.PODZOL, Blocks.DIRT, Blocks.TUFF, Blocks.GRAVEL, Blocks.MOSS_BLOCK);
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
        counts.has(Blocks.GRAY_CONCRETE_POWDER, Blocks.BASALT, Blocks.MAGMA_BLOCK);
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
        counts.has(Blocks.PURPUR_BLOCK, Blocks.OBSIDIAN, Blocks.END_STONE_BRICKS);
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
        ServerLevel level = helper.getLevel();
        RegistryAccess access = level.registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        Holder<Biome> our = biomes.getHolder(ResourceLocation.parse(ours)).orElseThrow();
        Halves source = new Halves(our, biomes.getHolderOrThrow(theirs));
        Holder<NoiseGeneratorSettings> land =
                access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(settings);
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
                    counts.add(now, usual);
                }
            }
        }
        return counts;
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

    /** Ours in the west of each chunk. */
    private static final class Halves extends BiomeSource {
        private final Holder<Biome> west;
        private final Holder<Biome> east;

        private Halves(Holder<Biome> west, Holder<Biome> east) {
            this.west = west;
            this.east = east;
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
            return SectionPos.sectionRelative(QuartPos.toBlock(x)) < 8 ? west : east;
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
