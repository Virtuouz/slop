package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Layers;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import io.github.virtuouz.slop.biomes.review.Nearest;
import io.github.virtuouz.slop.biomes.review.Search;
import io.github.virtuouz.slop.biomes.review.Spots;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * How long a chunk takes with and without each biome. Run by hand, never by the tests: {@code
 * ./gradlew :mods:biomes:runBiomeTimes}, for one biome with {@code -Pbiome=<id>}. The README says
 * how to read it.
 *
 * <p>The task's data pack has each of the three dimensions a second time under another id, which no
 * biome file names. With {@code -PshapeTimes} the copy gets the same biomes without their height
 * offsets. Otherwise the same seed makes the same land there without our biomes.
 */
public final class BiomeTimes implements ModInitializer {
    /** Chunks across each square that is made. */
    private static final int SIDE = 8;

    private static final boolean SHAPE = Boolean.getBoolean("slop.biomes.shapeTimes");

    private static final int WITHIN = 16_384;

    /** Where to search from, so that the squares are in different lands. */
    private static final int[][] STARTS = {
        {0, 0}, {10_000, 0}, {-10_000, 0}, {0, 10_000}, {0, -10_000}, {10_000, 10_000}
    };

    private static final List<String> DIMENSIONS = List.of("overworld", "the_nether", "the_end");

    /** Time in milliseconds: on the clock, and of the processor for all threads together. */
    private record Time(double clock, double processor) {
        private Time plus(Time other) {
            return new Time(clock + other.clock, processor + other.processor);
        }
    }

    @Override
    public void onInitialize() {
        String asked = System.getProperty("slop.biomes.times");
        if (asked != null) {
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                try {
                    measure(server, asked);
                } finally {
                    server.halt(false);
                }
            });
        }
    }

    private static void measure(MinecraftServer server, String asked) {
        List<String> table = new ArrayList<>();
        if (SHAPE) {
            table.add("Overworld with and without shape.raise, same biomes and ground");
        }
        table.add(
                String.format(
                        Locale.ROOT,
                        "%-36s %7s %6s %16s %16s",
                        "biome",
                        "chunks",
                        "of it",
                        "clock ms/chunk",
                        "processor ms"));
        for (String dimension : SHAPE ? List.of("overworld") : DIMENSIONS) {
            ServerLevel with = level(server, "minecraft", dimension);
            ServerLevel without = level(server, "slop_biomes_time", dimension);
            Layer live = Layer.of(with.getChunkSource().randomState().sampler());
            if (SHAPE
                    && (live == null || Terrain.of(with.getChunkSource().randomState()) == null)) {
                throw new IllegalStateException("No Overworld shape to time");
            }
            if (live == null) {
                continue;
            }
            Layer layer = SHAPE ? sameBiomes(without, live) : live;
            // The first chunks of a run are slow, as Java hasn't compiled the code yet.
            make(with, -3000, -3000, 2 * SIDE);
            make(without, -3000, -3000, 2 * SIDE);
            layer.biomes().stream()
                    .filter(biome ->
                            !SHAPE || OwnBiome.of(biome.value()).orElseThrow().raise() != 0)
                    .filter(biome -> asked.equals("all") || asked.equals(id(biome)))
                    .forEach(biome -> table.add(line(with, without, layer, biome)));
        }
        table.forEach(line -> SlopBiomes.LOGGER.info("{}", line));
        String name = SHAPE ? "shape_times.txt" : "biome_times.txt";
        Path file = FabricLoader.getInstance().getGameDir().resolve(name);
        try {
            Files.write(file, table);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        SlopBiomes.LOGGER.info("Written to {}", file.toAbsolutePath());
    }

    /** A third layer for the search, so that finding the land warms neither side's caches. */
    private static Layer sameBiomes(ServerLevel copy, Layer layer) {
        NoiseBasedChunkGenerator generator =
                (NoiseBasedChunkGenerator) copy.getChunkSource().getGenerator();
        RandomState state = copy.getChunkSource().randomState();
        if (Layer.of(state.sampler()) != null || Terrain.of(state) != null) {
            throw new IllegalStateException("The timing dimension already has biomes from files");
        }
        RandomState usual =
                RandomState.create(
                        generator.generatorSettings().value(),
                        copy.registryAccess().lookupOrThrow(Registries.NOISE),
                        copy.getSeed());
        LayerMaker.Dimension map =
                new LayerMaker.Dimension(
                        Level.OVERWORLD,
                        generator.getBiomeSource(),
                        usual.sampler(),
                        copy.getSeed(),
                        1,
                        copy.getMaxBuildHeight());
        var biomes = copy.registryAccess().registryOrThrow(Registries.BIOME);
        Layer other = LayerMaker.make(biomes, layer.biomes(), map, SlopBiomes.settings());
        Layers.attach(generator, state, other);
        return LayerMaker.make(biomes, layer.biomes(), map, SlopBiomes.settings());
    }

    private static ServerLevel level(MinecraftServer server, String namespace, String path) {
        return server.getLevel(
                ResourceKey.create(
                        Registries.DIMENSION,
                        ResourceLocation.fromNamespaceAndPath(namespace, path)));
    }

    private static String id(Holder<Biome> biome) {
        return OwnBiome.of(biome.value()).orElseThrow().id().toString();
    }

    private static String line(
            ServerLevel with, ServerLevel without, Layer layer, Holder<Biome> biome) {
        Spot spot =
                OwnBiome.of(biome.value())
                        .orElseThrow()
                        .location()
                        .dimensions()
                        .get(with.dimension().location().toString());
        List<Search.Point> squares = new ArrayList<>();
        Time there = new Time(0, 0);
        Time gone = new Time(0, 0);
        int ours = 0;
        for (int[] start : STARTS) {
            Nearest.Found found =
                    Nearest.find(layer, biome, spot, start[0], start[1], WITHIN, () -> true);
            if (found == null) {
                continue;
            }
            Search.Is is = (x, z) -> isAt(layer, biome, x, found.y(), z);
            Search.Point middle = Spots.of(is, new Search.Point(found.x(), found.z())).middle();
            int chunkX = (middle.x() >> 4) - SIDE / 2;
            int chunkZ = (middle.z() >> 4) - SIDE / 2;
            // Land is only made once, so no two squares may touch.
            if (squares.stream()
                    .anyMatch(other -> other.distance(middle.x(), middle.z()) < 48 * 16)) {
                continue;
            }
            squares.add(middle);
            // Lets go of the chunks of the squares before, outside of what is timed.
            forget(with);
            forget(without);
            for (int x = 8; x < SIDE * 16; x += 16) {
                for (int z = 8; z < SIDE * 16; z += 16) {
                    ours += is.at(chunkX * 16 + x, chunkZ * 16 + z) ? 1 : 0;
                }
            }
            // Turns about, so that neither is always first.
            if (squares.size() % 2 == 0) {
                there = there.plus(make(with, chunkX, chunkZ, SIDE));
                gone = gone.plus(make(without, chunkX, chunkZ, SIDE));
            } else {
                gone = gone.plus(make(without, chunkX, chunkZ, SIDE));
                there = there.plus(make(with, chunkX, chunkZ, SIDE));
            }
        }
        int chunks = squares.size() * SIDE * SIDE;
        if (chunks == 0) {
            return id(biome) + ": no land within " + WITHIN + " blocks";
        }
        return String.format(
                Locale.ROOT,
                "%-36s %7d %5.0f%% %16s %16s%n%-36s %7s %6s %16s %16s",
                id(biome),
                chunks,
                100.0 * ours / chunks,
                String.format(Locale.ROOT, "%.1f", there.clock / chunks),
                String.format(Locale.ROOT, "%.1f", there.processor / chunks),
                SHAPE ? "  same biome without raise" : "  the same land without it",
                "",
                "",
                String.format(Locale.ROOT, "%.1f", gone.clock / chunks),
                String.format(Locale.ROOT, "%.1f", gone.processor / chunks));
    }

    private static boolean isAt(Layer layer, Holder<Biome> biome, int x, int y, int z) {
        int quartX = QuartPos.fromBlock(x);
        int quartY = QuartPos.fromBlock(y);
        int quartZ = QuartPos.fromBlock(z);
        return layer.at(quartX, quartY, quartZ, layer.usual(quartX, quartY, quartZ)) == biome;
    }

    /** Makes a square of chunks in full, with all the work around it that this takes. */
    private static Time make(ServerLevel level, int chunkX, int chunkZ, int side) {
        long clock = System.nanoTime();
        long processor = processor();
        for (int x = chunkX; x < chunkX + side; x++) {
            for (int z = chunkZ; z < chunkZ + side; z++) {
                level.getChunk(x, z, ChunkStatus.FULL, true);
            }
        }
        return new Time((System.nanoTime() - clock) / 1e6, (processor() - processor) / 1e6);
    }

    /** The game saves and unloads what nobody needs, which it only does between ticks. */
    private static void forget(ServerLevel level) {
        level.getChunkSource().tick(() -> true, false);
    }

    private static long processor() {
        return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toNanos();
    }
}
