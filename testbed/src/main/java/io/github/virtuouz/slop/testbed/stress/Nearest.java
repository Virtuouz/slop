package io.github.virtuouz.slop.testbed.stress;

import io.github.virtuouz.slop.core.api.world.StructureSearch;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import io.github.virtuouz.slop.core.impl.perf.Table;
import io.github.virtuouz.slop.poi.SlopPoi;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.Nullable;

/**
 * The core's search for the nearest structure, which runs beside the server, from places in new
 * land. One at a time, one step in each tick.
 */
final class Nearest {
    private static final String MOD = "slop_testbed";
    private static final int ATTEMPTS = 10;

    /**
     * @param visited how many of the nearest places are known already, for a player who has seen
     *     much
     * @param only null for no search at all, to see how long the ticks are by themselves
     */
    private record Case(
            String name, int blocks, int visited, @Nullable Predicate<Holder<Structure>> only) {}

    private static final TagKey<Structure> SKIPS =
            TagKey.create(
                    Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath("slop_armor", "wayfinder_skips"));

    private static final List<Case> CASES =
            List.of(
                    new Case("no search, for comparison", 0, 0, null),
                    new Case(
                            "what Wayfinder looks for", 5000, 0, structure -> !structure.is(SKIPS)),
                    new Case(
                            "the same with 100 places visited",
                            5000,
                            100,
                            structure -> !structure.is(SKIPS)),
                    new Case(
                            "the same without Slop POI",
                            5000,
                            0,
                            structure -> !structure.is(SKIPS) && !ours(structure)),
                    new Case("only Slop POI", 5000, 0, Nearest::ours),
                    // Rare, so mostly every spot in reach is looked at.
                    new Case(
                            "woodland mansions",
                            5000,
                            0,
                            structure -> structure.is(BuiltinStructures.WOODLAND_MANSION)));

    private final List<double[]> times = new ArrayList<>();
    private int asked;
    private final LongSet visited = new LongOpenHashSet();
    private boolean waiting;
    private int idle;
    private int hits;
    private int failed;

    private static boolean ours(Holder<Structure> structure) {
        return structure
                .unwrapKey()
                .filter(key -> key.location().getNamespace().equals(SlopPoi.MOD_ID))
                .isPresent();
    }

    /**
     * @return whether every search has answered
     */
    boolean step(ServerLevel level, Table table) {
        if (waiting) {
            return false;
        }
        if (asked == CASES.size() * ATTEMPTS) {
            return true;
        }
        Case now = CASES.get(asked / ATTEMPTS);
        if (now.only == null) {
            idle(level, table, now);
            return false;
        }
        // Whoever has visited much stays where that is.
        int attempt = now.visited > 0 ? ATTEMPTS : asked % ATTEMPTS;
        waiting = true;
        Recorder.start(level.getServer());
        long began = System.nanoTime();
        StructureSearch.near(level, new BlockPos(-32000 - attempt * 8000, 64, 32000), now.blocks)
                .only(now.only)
                .except(visited)
                .start(
                        MOD,
                        "nearest",
                        () -> true,
                        found -> {
                            if (now.visited > 0 && found.isPresent()) {
                                visited.add(found.get().chunk().toLong());
                                if (visited.size() <= now.visited) {
                                    Recorder.stop();
                                    waiting = false;
                                    return;
                                }
                            }
                            hits += found.isPresent() ? 1 : 0;
                            done(table, now, System.nanoTime() - began);
                        },
                        () -> {
                            failed++;
                            done(table, now, System.nanoTime() - began);
                        });
        return false;
    }

    private void idle(ServerLevel level, Table table, Case now) {
        if (idle == 0) {
            Recorder.start(level.getServer());
        }
        // About as long as a search takes.
        if (++idle > 10) {
            idle = 0;
            done(table, now, 0);
        }
    }

    private void done(Table table, Case now, long took) {
        Snapshot shot = Recorder.snapshot();
        Recorder.stop();
        times.add(
                new double[] {
                    took / 1e6,
                    shot.part(MOD, "job: structures").serverNanos() / 1e6,
                    Arrays.stream(shot.tickNanos()).max().orElse(0) / 1e6
                });
        waiting = false;
        asked++;
        if (asked % ATTEMPTS > 0) {
            return;
        }
        String row = "nearest structure: " + now.name;
        String[] names = {"answered_after_ms", "server_thread_ms", "longest_tick_ms"};
        for (int i = 0; i < names.length; i++) {
            int column = i;
            double[] sorted = times.stream().mapToDouble(each -> each[column]).sorted().toArray();
            table.add("search", row, "median_" + names[i], sorted[sorted.length / 2]);
            table.add("search", row, "longest_" + names[i], sorted[sorted.length - 1]);
        }
        table.add("search", row, "found_of_" + ATTEMPTS, hits);
        table.add("search", row, "failed", failed);
        times.clear();
        visited.clear();
        hits = 0;
        failed = 0;
    }
}
