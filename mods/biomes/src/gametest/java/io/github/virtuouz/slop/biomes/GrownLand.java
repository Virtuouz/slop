package io.github.virtuouz.slop.biomes;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.biomes.growth.BareLand;
import io.github.virtuouz.slop.biomes.growth.Grower;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * A piece of ordinary hilly land, made chunk by chunk without the game's own machinery. So a test
 * decides which chunk is next, and sees when one looks or writes farther than it may.
 */
final class GrownLand implements InvocationHandler {
    static final long SEED = 382;
    static final int ROOF = 180;

    /** Chunks to each side of the middle that grow, and one more that is only land. */
    static final int AROUND = 2;

    /** The game lets a chunk that grows write this far and look for structures that far. */
    private static final int WRITES = 1;

    private static final int STRUCTURES = 8;

    /** Everything that is the same however often the land is made. */
    record Plan(
            ServerLevel level,
            Registry<Biome> biomes,
            NoiseBasedChunkGenerator generator,
            RandomState state,
            Grower grower,
            ChunkPos middle) {
        static Plan of(ServerLevel level, Holder<Biome> west, Holder<Biome> east) {
            boolean roof = level.dimensionType().hasCeiling();
            RegistryAccess access = level.registryAccess();
            Holder<NoiseGeneratorSettings> settings =
                    access.registryOrThrow(Registries.NOISE_SETTINGS)
                            .getHolderOrThrow(
                                    roof
                                            ? NoiseGeneratorSettings.NETHER
                                            : NoiseGeneratorSettings.OVERWORLD);
            RandomState state =
                    RandomState.create(
                            settings.value(), access.lookupOrThrow(Registries.NOISE), SEED);
            // Where the land is doesn't depend on the biomes.
            ChunkPos middle =
                    roof
                            ? new ChunkPos(12, -9)
                            : middle(
                                    level,
                                    new NoiseBasedChunkGenerator(new Two(west, east, 0), settings),
                                    state);
            NoiseBasedChunkGenerator generator =
                    new NoiseBasedChunkGenerator(
                            new Two(west, east, middle.getMiddleBlockX()), settings);
            return new Plan(
                    level,
                    access.registryOrThrow(Registries.BIOME),
                    generator,
                    state,
                    new Grower(SEED, generator, state, level, roof),
                    middle);
        }

        /** The first place that is above the sea all around. */
        private static ChunkPos middle(
                ServerLevel level, NoiseBasedChunkGenerator generator, RandomState state) {
            for (int i = 0; ; i++) {
                ChunkPos middle = new ChunkPos(i * 16, 0);
                boolean dry = true;
                for (int side = 0; side < 9; side++) {
                    int x = middle.getMiddleBlockX() + (side % 3 - 1) * 40;
                    int z = middle.getMiddleBlockZ() + (side / 3 - 1) * 40;
                    int height =
                            generator.getBaseHeight(
                                    x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
                    dry &= height > 64 && height < 110;
                }
                if (dry) {
                    return middle;
                }
            }
        }
    }

    final Map<BlockPos, BeehiveBlockEntity> nests = new HashMap<>();
    private final Plan plan;
    private Grower grower;
    private final Map<ChunkPos, ProtoChunk> chunks = new HashMap<>();
    private final Map<ChunkPos, ProtoChunk> far = new HashMap<>();
    private final WorldGenLevel world;
    // What was there before anything grew.
    private final Map<BlockPos, BlockState> before = new HashMap<>();
    private final Map<ChunkPos, byte[]> notes = new HashMap<>();
    private ChunkPos growing;

    GrownLand(Plan plan) {
        this.plan = plan;
        grower = plan.grower;
        world =
                (WorldGenLevel)
                        Proxy.newProxyInstance(
                                GrownLand.class.getClassLoader(),
                                new Class<?>[] {WorldGenLevel.class},
                                this);
        ChunkPos.rangeClosed(plan.middle, AROUND + 1).forEach(pos -> chunks.put(pos, land(pos)));
    }

    private ProtoChunk land(ChunkPos pos) {
        ProtoChunk chunk = empty(pos);
        NoiseBasedChunkGenerator generator = plan.generator;
        BiomeSource source = generator.getBiomeSource();
        chunk.fillBiomesFromNoise(source, plan.state.sampler());
        chunk.setPersistedStatus(ChunkStatus.BIOMES);
        StructureManager none = new NoStructures(plan.level);
        generator.fillFromNoise(Blender.empty(), plan.state, none, chunk).join();
        BiomeManager manager =
                new BiomeManager(
                        (x, y, z) -> source.getNoiseBiome(x, y, z, plan.state.sampler()), SEED);
        generator.buildSurface(
                chunk,
                new WorldGenerationContext(generator, plan.level),
                plan.state,
                none,
                manager,
                plan.biomes,
                Blender.empty());
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        BareLand.Carrier carrier = (BareLand.Carrier) chunk;
        BareLand land = BareLand.note(chunk, plan.level.dimensionType().hasCeiling());
        carrier.slopBiomes$bareLand(land);
        notes.put(pos, land.save());
        return chunk;
    }

    private ProtoChunk empty(ChunkPos pos) {
        return new ProtoChunk(pos, UpgradeData.EMPTY, plan.level, plan.biomes, null);
    }

    /** Count the same cave floors on both runs, before adding a gap over one branch. */
    void underRoof() {
        chunks.forEach((at, chunk) -> {
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            at.getBlockAt(0, ROOF, 0), at.getBlockAt(15, ROOF, 15))) {
                chunk.setBlockState(pos, Blocks.NETHERRACK.defaultBlockState(), false);
            }
            BareLand land = BareLand.look(chunk, true);
            carrier(at).slopBiomes$bareLand(land);
            notes.put(at, land.save());
        });
    }

    /** Everything as it was before anything grew. */
    void bare() {
        before.forEach(
                (pos, state) -> chunks.get(new ChunkPos(pos)).setBlockState(pos, state, false));
        before.clear();
        nests.clear();
        notes.forEach((pos, note) -> carrier(pos).slopBiomes$bareLand(BareLand.load(note)));
    }

    private BareLand.Carrier carrier(ChunkPos pos) {
        return (BareLand.Carrier) chunks.get(pos);
    }

    /** As a chunk that an older version of the mod made, or the game without it. */
    void forget(ChunkPos pos) {
        carrier(pos).slopBiomes$bareLand(null);
    }

    /** What has grown so far, block by block. */
    Map<BlockPos, BlockState> grown() {
        Map<BlockPos, BlockState> grown = new HashMap<>();
        before.forEach((pos, was) -> {
            BlockState now = at(pos);
            if (now != was) {
                grown.put(pos, now);
            }
        });
        return grown;
    }

    /** As after a restart in the middle of it. */
    void saveAndLoad() {
        // A restart also loses the cache of large trees.
        grower =
                new Grower(
                        SEED,
                        plan.generator,
                        plan.state,
                        plan.level,
                        plan.level.dimensionType().hasCeiling());
        for (ChunkPos pos : chunks.keySet()) {
            BareLand.Carrier carrier = carrier(pos);
            carrier.slopBiomes$bareLand(BareLand.load(carrier.slopBiomes$bareLand().save()));
        }
    }

    void grow(ChunkPos pos) {
        growing = pos;
        grower.grow(world, pos);
    }

    void grow() {
        ChunkPos.rangeClosed(plan.middle, AROUND).forEach(this::grow);
    }

    Plan plan() {
        return plan;
    }

    /** All chunks that there is land in, also those at the rim that nothing grows from. */
    Map<ChunkPos, ProtoChunk> chunks() {
        return chunks;
    }

    BlockState at(BlockPos pos) {
        ProtoChunk chunk = chunks.get(new ChunkPos(pos));
        return chunk.getBlockState(pos);
    }

    boolean has(BlockPos pos) {
        return chunks.containsKey(new ChunkPos(pos)) && !world.isOutsideBuildHeight(pos);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        switch (method.getName()) {
            case "getBlockEntity" -> {
                if (args.length == 1) {
                    BlockPos pos = ((BlockPos) args[0]).immutable();
                    return at(pos).is(Blocks.BEE_NEST)
                            ? nests.computeIfAbsent(
                                    pos, key -> new BeehiveBlockEntity(key, at(key)))
                            : null;
                }
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            case "getBlockState" -> {
                return near((BlockPos) args[0]).getBlockState((BlockPos) args[0]);
            }
            case "getFluidState" -> {
                return near((BlockPos) args[0]).getFluidState((BlockPos) args[0]);
            }
            case "setBlock" -> {
                BlockPos pos = ((BlockPos) args[0]).immutable();
                BlockState was = near(pos).setBlockState(pos, (BlockState) args[1], false);
                before.putIfAbsent(pos, was);
                return true;
            }
            case "getChunk" -> {
                // The shorter forms of it lead here.
                if (args.length == 4) {
                    return chunk(new ChunkPos((int) args[0], (int) args[1]), (ChunkStatus) args[2]);
                }
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            case "getSeed" -> {
                return SEED;
            }
            default -> {
                // The rest is as in any level.
            }
        }
        try {
            return method.isDefault()
                    ? InvocationHandler.invokeDefault(proxy, method, args)
                    : method.invoke(plan.level, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private ProtoChunk near(BlockPos pos) {
        return chunk(new ChunkPos(pos), ChunkStatus.CARVERS);
    }

    private ProtoChunk chunk(ChunkPos pos, ChunkStatus status) {
        boolean land = status.isOrAfter(ChunkStatus.STRUCTURE_REFERENCES);
        int away = growing.getChessboardDistance(pos);
        if (away > (land ? WRITES : STRUCTURES)) {
            throw new IllegalStateException(growing + " asked for " + pos + " at " + status);
        }
        ProtoChunk chunk = chunks.get(pos);
        return chunk != null ? chunk : far.computeIfAbsent(pos, this::empty);
    }

    /** One biome in the west and one in the east. */
    private static final class Two extends BiomeSource {
        private final Holder<Biome> west;
        private final Holder<Biome> east;
        private final int border;

        private Two(Holder<Biome> west, Holder<Biome> east, int border) {
            this.west = west;
            this.east = east;
            this.border = border;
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
            return QuartPos.toBlock(x) < border ? west : east;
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
