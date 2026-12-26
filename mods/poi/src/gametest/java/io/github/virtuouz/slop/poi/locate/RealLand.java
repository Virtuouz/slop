package io.github.virtuouz.slop.poi.locate;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import io.github.virtuouz.slop.poi.world.PoiStructure;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jetbrains.annotations.Nullable;

/**
 * A dimension of an ordinary world without the world: only what the search for places asks. It
 * counts the columns the generator is asked for, which is nearly all the work there is and the same
 * on every machine.
 */
final class RealLand {
    /** The game's own generator, counted. It can't make chunks. */
    static final class Counted extends ChunkGenerator {
        private final NoiseBasedChunkGenerator generator;
        final LongAdder columns = new LongAdder();
        final LongAdder heights = new LongAdder();

        private Counted(NoiseBasedChunkGenerator generator) {
            super(generator.getBiomeSource());
            this.generator = generator;
        }

        @Override
        public NoiseColumn getBaseColumn(
                int x, int z, LevelHeightAccessor accessor, RandomState random) {
            columns.increment();
            return generator.getBaseColumn(x, z, accessor, random);
        }

        @Override
        public int getBaseHeight(
                int x,
                int z,
                Heightmap.Types type,
                LevelHeightAccessor accessor,
                RandomState random) {
            heights.increment();
            return generator.getBaseHeight(x, z, type, accessor, random);
        }

        @Override
        public int getGenDepth() {
            return generator.getGenDepth();
        }

        @Override
        public int getSeaLevel() {
            return generator.getSeaLevel();
        }

        @Override
        public int getMinY() {
            return generator.getMinY();
        }

        @Override
        protected MapCodec<? extends ChunkGenerator> codec() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void applyCarvers(
                WorldGenRegion region,
                long seed,
                RandomState random,
                BiomeManager biomes,
                StructureManager structures,
                ChunkAccess chunk,
                GenerationStep.Carving step) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void buildSurface(
                WorldGenRegion region,
                StructureManager structures,
                RandomState random,
                ChunkAccess chunk) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void spawnOriginalMobs(WorldGenRegion region) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<ChunkAccess> fillFromNoise(
                Blender blender,
                RandomState random,
                StructureManager structures,
                ChunkAccess chunk) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void addDebugScreenInfo(List<String> list, RandomState random, BlockPos pos) {
            throw new UnsupportedOperationException();
        }
    }

    final String name;
    final Counted generator;
    final long seed;
    private final MinecraftServer server;
    private final LevelHeightAccessor heights;
    private final RandomState random;

    private RealLand(
            String name,
            MinecraftServer server,
            BiomeSource biomes,
            ResourceKey<NoiseGeneratorSettings> settings,
            LevelHeightAccessor heights,
            long seed) {
        this.name = name;
        this.server = server;
        this.heights = heights;
        this.seed = seed;
        RegistryAccess registries = server.registryAccess();
        this.generator =
                new Counted(
                        new NoiseBasedChunkGenerator(
                                biomes,
                                registries
                                        .registryOrThrow(Registries.NOISE_SETTINGS)
                                        .getHolderOrThrow(settings)));
        this.random = RandomState.create(registries.asGetterLookup(), settings, seed);
    }

    static RealLand overworld(MinecraftServer server, long seed) {
        return new RealLand(
                "overworld",
                server,
                preset(server, MultiNoiseBiomeSourceParameterLists.OVERWORLD),
                NoiseGeneratorSettings.OVERWORLD,
                LevelHeightAccessor.create(-64, 384),
                seed);
    }

    static RealLand nether(MinecraftServer server, long seed) {
        return new RealLand(
                "nether",
                server,
                preset(server, MultiNoiseBiomeSourceParameterLists.NETHER),
                NoiseGeneratorSettings.NETHER,
                LevelHeightAccessor.create(0, 256),
                seed);
    }

    static RealLand end(MinecraftServer server, long seed) {
        return new RealLand(
                "end",
                server,
                TheEndBiomeSource.create(server.registryAccess().lookupOrThrow(Registries.BIOME)),
                NoiseGeneratorSettings.END,
                LevelHeightAccessor.create(0, 256),
                seed);
    }

    private static BiomeSource preset(
            MinecraftServer server, ResourceKey<MultiNoiseBiomeSourceParameterList> preset) {
        return MultiNoiseBiomeSource.createFromPreset(
                server.registryAccess()
                        .registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                        .getHolderOrThrow(preset));
    }

    SiteFinder.Request at(ChunkPos chunk) {
        return new SiteFinder.Request(
                generator, heights, random, chunk, seed, server.registryAccess(), null);
    }

    void column(int x, int z) {
        generator.getBaseColumn(x, z, heights, random);
    }

    void height(int x, int z) {
        generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
    }

    void biome(int x, int y, int z) {
        generator.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, random.sampler());
    }

    Holder<Structure> structure(String id) {
        return server.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(
                        ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id)));
    }

    /**
     * What {@link Locate#copy} gives for a new world, none of whose chunks were made.
     *
     * @param wanted null for every place
     */
    Locate.Input input(@Nullable Holder<Structure> wanted, BlockPos from) {
        RegistryAccess registries = server.registryAccess();
        ChunkGeneratorStructureState state =
                ChunkGeneratorStructureState.createForNormal(
                        random,
                        seed,
                        generator.getBiomeSource(),
                        registries.lookupOrThrow(Registries.STRUCTURE_SET));
        List<Locate.Spread> spreads = new ArrayList<>();
        for (var set : state.possibleStructureSets()) {
            Set<Holder<Structure>> here = new LinkedHashSet<>();
            set.value().structures().stream()
                    .map(entry -> entry.structure())
                    .filter(structure -> wanted == null || structure.value() == wanted.value())
                    .filter(structure -> structure.value() instanceof PoiStructure)
                    .forEach(here::add);
            if (!here.isEmpty()
                    && set.value().placement() instanceof RandomSpreadStructurePlacement spread) {
                spreads.add(new Locate.Spread(spread, here, set.value().structures()));
            }
        }
        return new Locate.Input(
                generator,
                generator.getBiomeSource(),
                random,
                registries,
                server.getStructureManager(),
                state,
                (chunk, visitor) -> CompletableFuture.completedFuture(null),
                heights,
                seed,
                true,
                from,
                List.copyOf(spreads));
    }
}
