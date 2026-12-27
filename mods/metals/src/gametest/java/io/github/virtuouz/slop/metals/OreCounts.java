package io.github.virtuouz.slop.metals;

import com.mojang.datafixers.util.Pair;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Counts ores in new land and takes the time. Run by hand, never by the tests: {@code ./gradlew
 * :mods:metals:runOreCounts}, and with {@code -Pwithout} for the game without Slop Metals, so it
 * uses nothing of it. The same seed makes the same land in both.
 */
public final class OreCounts implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_metals_test");

    /** Chunks across each square. */
    private static final int SIDE = 16;

    @Override
    public void onInitialize() {
        String name = System.getProperty("slop.metals.counts");
        if (name != null) {
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                try {
                    measure(server.overworld(), name);
                } finally {
                    server.halt(false);
                }
            });
        }
    }

    private static void measure(ServerLevel level, String name) {
        List<String> lines = new ArrayList<>();
        // So that starting up doesn't count.
        square(level, new ChunkPos(-200, -200), 6, null);
        // Away from the start, where the server has made land already.
        lines.addAll(square(level, new ChunkPos(100, 100), SIDE, "anywhere"));
        lines.addAll(square(level, new ChunkPos(100, 200), SIDE, "elsewhere"));
        Pair<BlockPos, Holder<Biome>> peak =
                level.findClosestBiome3d(
                        biome ->
                                biome.is(Biomes.SNOWY_SLOPES)
                                        || biome.is(Biomes.FROZEN_PEAKS)
                                        || biome.is(Biomes.JAGGED_PEAKS),
                        new BlockPos(0, 100, 0),
                        6400,
                        32,
                        64);
        if (peak != null) {
            ChunkPos middle = new ChunkPos(peak.getFirst());
            ChunkPos corner = new ChunkPos(middle.x - SIDE / 2, middle.z - SIDE / 2);
            lines.addAll(square(level, corner, SIDE, "cold mountains"));
        }
        lines.forEach(line -> LOGGER.info("{}", line));
        Path file = FabricLoader.getInstance().getGameDir().resolve("counts-" + name + ".txt");
        try {
            Files.write(file, lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> square(ServerLevel level, ChunkPos corner, int side, String name) {
        List<ChunkAccess> chunks = new ArrayList<>();
        long begin = System.nanoTime();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                chunks.add(level.getChunk(corner.x + x, corner.z + z, ChunkStatus.FEATURES, true));
            }
        }
        double time = (System.nanoTime() - begin) / 1e6 / chunks.size();
        if (name == null) {
            return List.of();
        }
        Map<String, int[]> found = new TreeMap<>();
        Map<String, Long> places = new TreeMap<>();
        Map<String, Integer> biomes = new TreeMap<>();
        for (ChunkAccess chunk : chunks) {
            Set<Holder<Biome>> here = new HashSet<>();
            LevelChunkSection[] sections = chunk.getSections();
            for (int index = 0; index < sections.length; index++) {
                LevelChunkSection section = sections[index];
                section.getBiomes().getAll(here::add);
                if (!section.maybeHas(OreCounts::isOre)) {
                    continue;
                }
                int bottom = chunk.getSectionYFromSectionIndex(index) * 16;
                for (int i = 0; i < 4096; i++) {
                    BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                    if (isOre(state)) {
                        String ore = name(state);
                        int y = bottom + (i >> 8);
                        int[] sum = found.computeIfAbsent(ore, key -> new int[] {0, 999, -999, 0});
                        sum[0]++;
                        sum[1] = Math.min(sum[1], y);
                        sum[2] = Math.max(sum[2], y);
                        sum[3] += y;
                        long place =
                                BlockPos.asLong(
                                        chunk.getPos().x * 16 + (i & 15),
                                        y,
                                        chunk.getPos().z * 16 + (i >> 4 & 15));
                        // Tells whether ores lie in the same places, in whatever order.
                        places.merge(ore, place * 0x9E3779B97F4A7C15L ^ place >>> 31, Long::sum);
                    }
                }
            }
            here.forEach(biome ->
                    biomes.merge(
                            biome.unwrapKey().orElseThrow().location().getPath(), 1, Integer::sum));
        }
        List<String> lines = new ArrayList<>();
        lines.add(
                String.format(
                        Locale.ROOT,
                        "%s: %d chunks, %.1f ms each, biomes %s",
                        name,
                        chunks.size(),
                        time,
                        biomes));
        found.forEach((ore, sum) ->
                lines.add(
                        String.format(
                                Locale.ROOT,
                                "  %-12s %6.1f a chunk, y %d to %d, middle %d, places %x",
                                ore,
                                (double) sum[0] / chunks.size(),
                                sum[1],
                                sum[2],
                                sum[3] / sum[0],
                                places.get(ore))));
        return lines;
    }

    private static boolean isOre(BlockState state) {
        String name = name(state);
        return name.endsWith("_ore") || name.startsWith("raw_");
    }

    private static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().replace("deepslate_", "");
    }
}
