package io.github.virtuouz.slop.metals;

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
import java.util.function.Predicate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Counts ores in new land and takes the time. Run by hand, never by the tests: {@code ./gradlew
 * :mods:metals:runOreCounts}, and with {@code -Pwithout} for the game without Slop Metals, so it
 * uses nothing of it. The same seed makes the same land in both.
 */
public final class OreCounts implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_metals_test");

    private static final Predicate<BlockState> LAVA =
            state -> state.getFluidState().is(FluidTags.LAVA);

    /** Chunks across each square. */
    private static final int SIDE = 16;

    /** Those of the tag {@code slop_metals:has_ore/silver}. */
    private static final List<ResourceKey<Biome>> COLD =
            List.of(
                    Biomes.GROVE,
                    Biomes.SNOWY_SLOPES,
                    Biomes.FROZEN_PEAKS,
                    Biomes.JAGGED_PEAKS,
                    Biomes.WINDSWEPT_HILLS,
                    Biomes.WINDSWEPT_GRAVELLY_HILLS,
                    Biomes.WINDSWEPT_FOREST);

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
        lines.addAll(square(level, coldest(level), SIDE, "cold mountains"));
        if (Boolean.getBoolean("slop.metals.counts.keep")) {
            // Nobody was here in the run before.
            lines.addAll(square(level, new ChunkPos(300, 300), SIDE, "new land in an old world"));
        }
        lines.forEach(line -> LOGGER.info("{}", line));
        Path file = FabricLoader.getInstance().getGameDir().resolve("counts-" + name + ".txt");
        try {
            Files.write(file, lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean isCold(Holder<Biome> biome) {
        return COLD.stream().anyMatch(biome::is);
    }

    /** The square with the most cold mountains far around, by the map alone. */
    private static ChunkPos coldest(ServerLevel level) {
        ChunkPos best = ChunkPos.ZERO;
        int most = -1;
        for (int x = -320; x <= 320; x += 8) {
            for (int z = -320; z <= 320; z += 8) {
                int cold = 0;
                for (int dx = 0; dx < SIDE; dx += 2) {
                    for (int dz = 0; dz < SIDE; dz += 2) {
                        int quartX = (x + dx) * 4;
                        int quartZ = (z + dz) * 4;
                        cold += isCold(level.getUncachedNoiseBiome(quartX, 30, quartZ)) ? 1 : 0;
                    }
                }
                if (cold > most) {
                    most = cold;
                    best = new ChunkPos(x, z);
                }
            }
        }
        return best;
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
        Map<String, List<String>> open = new TreeMap<>();
        Map<String, Integer> hot = new TreeMap<>();
        int cold = 0;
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
                        BlockPos at =
                                new BlockPos(
                                        chunk.getPos().getBlockX(i & 15),
                                        y,
                                        chunk.getPos().getBlockZ(i >> 4 & 15));
                        if (near(level, at, 1, BlockState::isAir)) {
                            List<String> seen = open.computeIfAbsent(ore, key -> new ArrayList<>());
                            // Those in daylight first, as they are the easiest to look at.
                            if (daylight(level, at)) {
                                seen.addFirst(at.toShortString());
                            } else {
                                seen.add(at.toShortString());
                            }
                        }
                        if (near(level, at, 3, LAVA)) {
                            hot.merge(ore, 1, Integer::sum);
                        }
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
            cold += here.stream().anyMatch(OreCounts::isCold) ? 1 : 0;
            here.forEach(biome ->
                    biomes.merge(
                            biome.unwrapKey().orElseThrow().location().getPath(), 1, Integer::sum));
        }
        List<String> lines = new ArrayList<>();
        lines.add(
                String.format(
                        Locale.ROOT,
                        "%s: %d chunks, %d with cold mountains, %.1f ms each, biomes %s",
                        name,
                        chunks.size(),
                        cold,
                        time,
                        biomes));
        found.forEach((ore, sum) ->
                lines.add(
                        String.format(
                                Locale.ROOT,
                                "  %-16s %6d, %6.1f a chunk, y %d to %d, middle %d, places %x",
                                ore,
                                sum[0],
                                (double) sum[0] / chunks.size(),
                                sum[1],
                                sum[2],
                                sum[3] / sum[0],
                                places.get(ore))));
        for (String ore : List.of("cobalt_ore", "bloodiron_ore")) {
            List<String> seen = open.getOrDefault(ore, List.of());
            lines.add(
                    String.format(
                            Locale.ROOT,
                            "  %s: %d within 3 blocks of lava, %d in the open, such as %s",
                            ore,
                            hot.getOrDefault(ore, 0),
                            seen.size(),
                            seen.stream().limit(12).toList()));
        }
        return lines;
    }

    private static boolean daylight(ServerLevel level, BlockPos at) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos there = at.relative(side);
            ChunkAccess chunk =
                    level.getChunk(
                            there.getX() >> 4, there.getZ() >> 4, ChunkStatus.FEATURES, true);
            if (chunk.getHeight(Heightmap.Types.WORLD_SURFACE, there.getX(), there.getZ())
                    < there.getY()) {
                return true;
            }
        }
        return false;
    }

    /** Along the axes, which is enough to find what one could see. */
    private static boolean near(
            ServerLevel level, BlockPos at, int far, Predicate<BlockState> what) {
        for (Direction side : Direction.values()) {
            for (int i = 1; i <= far; i++) {
                BlockPos there = at.relative(side, i);
                ChunkAccess chunk =
                        level.getChunk(
                                there.getX() >> 4, there.getZ() >> 4, ChunkStatus.FEATURES, true);
                if (what.test(chunk.getBlockState(there))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isOre(BlockState state) {
        String name = name(state);
        return name.endsWith("_ore") || name.startsWith("raw_");
    }

    private static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().replace("deepslate_", "");
    }
}
