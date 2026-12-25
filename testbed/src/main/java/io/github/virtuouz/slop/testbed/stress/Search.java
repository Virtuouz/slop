package io.github.virtuouz.slop.testbed.stress;

import io.github.virtuouz.slop.core.impl.perf.Table;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.LongAdder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * The search for places of the POI engine. Where the engine's places are part of world generation,
 * the game makes the searches itself, and {@code /locate} is timed. Where they aren't yet, a search
 * is made for new chunks on the worker threads, and on the server thread as {@code /locate} would.
 */
final class Search {
    /** Chunks apart, as structures are spaced. */
    private static final int SPACING = 8;

    private static final int RINGS = 8;

    private final LongAdder searches = new LongAdder();
    private final LongAdder found = new LongAdder();
    private final LongAdder columns = new LongAdder();
    private final LongAdder nanos = new LongAdder();
    private volatile boolean active;

    void register() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            ChunkPos pos = chunk.getPos();
            if (active
                    && structures(level).isEmpty()
                    && Math.floorMod(pos.x, SPACING) == 0
                    && Math.floorMod(pos.z, SPACING) == 0) {
                for (Recipe recipe : recipes()) {
                    Util.backgroundExecutor().execute(() -> search(level, pos, recipe));
                }
            }
        });
    }

    void start(ServerLevel level) {
        active = true;
    }

    private static List<Recipe> recipes() {
        return SlopPoi.catalog().recipes().values().stream()
                .sorted(Comparator.comparing(Recipe::id))
                .toList();
    }

    /** The engine's places as the game knows them; empty while they are not built into worlds. */
    private static List<ResourceLocation> structures(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).keySet().stream()
                .filter(id -> id.getNamespace().equals(SlopPoi.MOD_ID))
                .sorted()
                .toList();
    }

    private SiteFinder.Result search(ServerLevel level, ChunkPos chunk, Recipe recipe) {
        var source = level.getChunkSource();
        long before = System.nanoTime();
        SiteFinder.Result result =
                SiteFinder.find(
                        new SiteFinder.Request(
                                source.getGenerator(),
                                level,
                                source.randomState(),
                                chunk,
                                level.getSeed(),
                                level.registryAccess(),
                                (middle, chunks) -> List.of()),
                        recipe);
        nanos.add(System.nanoTime() - before);
        searches.increment();
        columns.add(result.columns());
        if (result.found().isPresent()) {
            found.increment();
        }
        return result;
    }

    void finish(ServerLevel level, Table table, List<String> notes) {
        active = false;
        long count = searches.sum();
        if (count > 0) {
            table.add("search", "new chunks, worker threads", "searches", count);
            table.add("search", "new chunks, worker threads", "found", found.sum());
            table.add("search", "new chunks, worker threads", "mean_ms", nanos.sum() / 1e6 / count);
            table.add(
                    "search",
                    "new chunks, worker threads",
                    "columns_mean",
                    (double) columns.sum() / count);
        }
        List<ResourceLocation> structures = structures(level);
        if (structures.isEmpty()) {
            notes.add(
                    "POI places aren't part of world generation in this build: /locate is stood"
                            + " in for by the same search, ring by ring on the server thread");
            for (Recipe recipe : recipes()) {
                List<Double> times = new ArrayList<>();
                int hits = 0;
                for (int attempt = 0; attempt < 5; attempt++) {
                    long before = System.nanoTime();
                    // Each time from land nothing has asked about yet.
                    if (locate(level, new ChunkPos(2000 + attempt * 500, 2000), recipe)) {
                        hits++;
                    }
                    times.add((System.nanoTime() - before) / 1e6);
                }
                add(table, "as /locate, " + recipe.id(), times, hits);
            }
        }
        List<String> targets =
                new ArrayList<>(structures.stream().map(ResourceLocation::toString).toList());
        // One of the game's own to compare with.
        targets.add("#minecraft:village");
        for (String target : targets) {
            List<Double> times = new ArrayList<>();
            int hits = 0;
            for (int attempt = 0; attempt < 5; attempt++) {
                var source =
                        level.getServer()
                                .createCommandSourceStack()
                                .withSuppressedOutput()
                                .withPosition(
                                        new net.minecraft.world.phys.Vec3(
                                                32000 + attempt * 8000, 64, 32000));
                long before = System.nanoTime();
                try {
                    level.getServer()
                            .getCommands()
                            .getDispatcher()
                            .execute("locate structure " + target, source);
                    hits++;
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                    // Nothing found, which also takes its time.
                }
                times.add((System.nanoTime() - before) / 1e6);
            }
            add(table, "/locate structure " + target, times, hits);
        }
    }

    private boolean locate(ServerLevel level, ChunkPos from, Recipe recipe) {
        for (int ring = 0; ring <= RINGS; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == ring
                            && search(
                                            level,
                                            new ChunkPos(
                                                    from.x + x * SPACING, from.z + z * SPACING),
                                            recipe)
                                    .found()
                                    .isPresent()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void add(Table table, String row, List<Double> times, int hits) {
        double[] sorted = times.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        table.add("search", row, "median_ms", sorted[sorted.length / 2]);
        table.add("search", row, "longest_ms", sorted[sorted.length - 1]);
        table.add("search", row, "found_of_" + sorted.length, hits);
        org.slf4j.LoggerFactory.getLogger("slop_stress")
                .info(
                        "{}: {} ms, {} found",
                        row,
                        Arrays.toString(
                                Arrays.stream(sorted)
                                        .mapToObj(t -> String.format(Locale.ROOT, "%.1f", t))
                                        .toArray()),
                        hits);
    }
}
