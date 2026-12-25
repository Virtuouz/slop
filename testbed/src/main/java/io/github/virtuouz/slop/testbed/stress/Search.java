package io.github.virtuouz.slop.testbed.stress;

import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import io.github.virtuouz.slop.core.impl.perf.Table;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.Util;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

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

    private static final int ATTEMPTS = 5;

    private final Map<Integer, String> answers = new HashMap<>();
    private final List<Double> answered = new ArrayList<>();
    private final List<Double> server = new ArrayList<>();
    private final List<Double> ticks = new ArrayList<>();
    private int asked;
    private List<String> waiting;
    private long began;
    private long commandNanos;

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

    /**
     * The same places with {@code /slop_poi locate}, one search at a time, one step in each tick.
     *
     * @return whether every search has answered
     */
    boolean beside(ServerLevel level, Table table) {
        active = false;
        List<ResourceLocation> structures = structures(level);
        int searches = structures.size() * ATTEMPTS;
        if (asked < searches && waiting == null) {
            waiting = new ArrayList<>();
            Recorder.start(level.getServer());
            began = System.nanoTime();
            run(
                    level,
                    "slop_poi locate " + structures.get(asked / ATTEMPTS),
                    asked % ATTEMPTS,
                    waiting);
            commandNanos = System.nanoTime() - began;
        } else if (waiting != null && waiting.size() > 1) {
            // The first line says that it searches, the second what was found.
            double took = (System.nanoTime() - began) / 1e6;
            Snapshot shot = Recorder.snapshot();
            Recorder.stop();
            Snapshot.Part job = shot.part("slop_poi", "job: locate");
            answers.put(asked, waiting.get(1));
            answered.add(took);
            server.add((commandNanos + job.serverNanos()) / 1e6);
            ticks.add(Arrays.stream(shot.tickNanos()).max().orElse(0) / 1e6);
            waiting = null;
            asked++;
            if (asked % ATTEMPTS == 0) {
                String row = "/slop_poi locate " + structures.get(asked / ATTEMPTS - 1);
                summary(table, row, "answered_after_ms", answered);
                summary(table, row, "server_thread_ms", server);
                summary(table, row, "longest_tick_ms", ticks);
                answered.clear();
                server.clear();
                ticks.clear();
            }
        }
        return asked >= searches;
    }

    private static void run(ServerLevel level, String command, int attempt, List<String> said) {
        var source =
                level.getServer()
                        .createCommandSourceStack()
                        .withSource(listener(said))
                        .withPosition(new Vec3(32000 + attempt * 8000, 64, 32000));
        level.getServer().getCommands().performPrefixedCommand(source, command);
    }

    private static CommandSource listener(List<String> said) {
        return new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                // Without the time it took, the same place reads the same.
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
    }

    private static void summary(Table table, String row, String name, List<Double> times) {
        double[] sorted = times.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        table.add("search", row, "median_" + name, sorted[sorted.length / 2]);
        table.add("search", row, "longest_" + name, sorted[sorted.length - 1]);
    }

    void finish(ServerLevel level, Table table, List<String> notes) {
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
        for (int target = 0; target < targets.size(); target++) {
            String name = targets.get(target);
            List<Double> times = new ArrayList<>();
            int hits = 0;
            int same = 0;
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                List<String> said = new ArrayList<>();
                var source =
                        level.getServer()
                                .createCommandSourceStack()
                                .withSource(listener(said))
                                .withPosition(new Vec3(32000 + attempt * 8000, 64, 32000));
                long before = System.nanoTime();
                try {
                    level.getServer()
                            .getCommands()
                            .getDispatcher()
                            .execute("locate structure " + name, source);
                    hits++;
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                    // Nothing found, which also takes its time.
                }
                times.add((System.nanoTime() - before) / 1e6);
                // The searches beside the server thread are in the same order.
                String beside = answers.get(target * ATTEMPTS + attempt);
                // The game throws for nothing found, and says nothing here.
                if (beside != null
                        && (said.isEmpty()
                                ? beside.startsWith("Found no ")
                                : beside.equals(said.get(0)))) {
                    same++;
                }
            }
            add(table, "/locate structure " + name, times, hits);
            if (target < structures.size()) {
                table.add("search", "/locate structure " + name, "same_answer", same);
            }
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
