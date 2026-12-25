package io.github.virtuouz.slop.core.impl.perf;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * A measurement as rows of numbers with fixed names, so that two can be laid side by side. The file
 * is a table with tabs between the columns, which spreadsheets open.
 */
public final class Table {
    /** By section, row and column, in the order they were added. */
    private final Map<String, Double> values = new LinkedHashMap<>();

    public void add(String section, String row, String column, double value) {
        values.put(section + "\t" + row + "\t" + column, value);
    }

    public Double get(String section, String row, String column) {
        return values.get(section + "\t" + row + "\t" + column);
    }

    /** Adds everything about one measurement under this name. */
    public void add(String section, Snapshot shot) {
        int ticks = Math.max(1, shot.ticks());
        double seconds = shot.ticks() / 20.0;
        add(section, "run", "ticks", shot.ticks());
        add(section, "run", "players", shot.players());
        add(section, "run", "ticks_per_second", shot.ticks() / shot.seconds());
        times(section, "server tick", shot.tickNanos());
        times(section, "server tick, cpu only", shot.cpuNanos());
        withoutHarness(section, shot);
        add(section, "memory", "MB_per_second", shot.allocatedBytes() / 1e6 / shot.seconds());
        add(section, "memory", "KB_per_tick", shot.allocatedBytes() / 1e3 / ticks);
        // Per second of game time, so that a slow server doesn't look like a quiet one.
        double players = Math.max(1, shot.players());
        add(
                section,
                "network",
                "packets_per_player_second",
                shot.packets() / players / Math.max(1e-9, seconds));
        long all = shot.packetBytes().values().stream().mapToLong(Long::longValue).sum();
        add(section, "network", "bytes_per_player_second", all / players / Math.max(1e-9, seconds));
        shot.packetBytes()
                .forEach((mod, bytes) ->
                        add(
                                section,
                                "network of " + mod,
                                "bytes_per_player_second",
                                bytes / players / Math.max(1e-9, seconds)));

        Map<String, long[]> mods = new TreeMap<>();
        for (Snapshot.Part part : shot.parts()) {
            long[] sum = mods.computeIfAbsent(part.mod(), unused -> new long[shot.ticks()]);
            for (int i = 0; i < part.perTick().length; i++) {
                sum[i] += part.perTick()[i];
            }
        }
        mods.forEach((mod, perTick) -> times(section, "mod " + mod, perTick));
        for (Snapshot.Part part : shot.parts()) {
            String row = "part " + part.mod() + " / " + part.name();
            times(section, row, part.perTick());
            add(section, row, "off_thread_ms_per_tick", part.otherNanos() / 1e6 / ticks);
            add(section, row, "calls_per_tick", (double) part.calls() / ticks);
            add(section, row, "KB_per_tick", part.allocatedBytes() / 1e3 / ticks);
            for (Perf.Work work : Perf.Work.values()) {
                if (part.work(work) > 0) {
                    add(
                            section,
                            row,
                            work.name().toLowerCase(Locale.ROOT) + "_per_tick",
                            (double) part.work(work) / ticks);
                }
            }
        }
    }

    /** The stress test reports its own work as the mod "harness". */
    private void withoutHarness(String section, Snapshot shot) {
        long[] left = shot.tickNanos().clone();
        boolean any = false;
        for (Snapshot.Part part : shot.parts()) {
            if (part.mod().equals("harness")) {
                any = true;
                for (int i = 0; i < part.perTick().length; i++) {
                    left[i] -= part.perTick()[i];
                }
            }
        }
        if (any) {
            times(section, "server tick without the test's own work", left);
        }
    }

    private void times(String section, String row, long[] nanos) {
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        double mean = Arrays.stream(sorted).average().orElse(0);
        add(section, row, "mean_ms", mean / 1e6);
        add(section, row, "median_ms", at(sorted, 0.5));
        add(section, row, "p95_ms", at(sorted, 0.95));
        add(section, row, "p99_ms", at(sorted, 0.99));
        add(section, row, "longest_ms", at(sorted, 1));
    }

    /** The value that this share of them don't exceed, in ms. */
    static double at(long[] sorted, double share) {
        if (sorted.length == 0) {
            return 0;
        }
        int index = (int) Math.ceil(share * sorted.length) - 1;
        return sorted[Math.clamp(index, 0, sorted.length - 1)] / 1e6;
    }

    /**
     * Writes the table. With an earlier one, each row also has its value then and the change.
     *
     * @param notes lines at the top about the run
     */
    public void write(Path file, List<String> notes, Table earlier) throws IOException {
        List<String> lines = new ArrayList<>();
        notes.forEach(note -> lines.add("# " + note));
        lines.add("section\trow\tcolumn\tvalue" + (earlier == null ? "" : "\tbefore\tchange"));
        values.forEach((key, value) -> {
            String line = key + "\t" + number(value);
            if (earlier != null) {
                Double before = earlier.values.get(key);
                line +=
                        before == null
                                ? "\t\t"
                                : "\t" + number(before) + "\t" + number(value - before);
            }
            lines.add(line);
        });
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, lines);
    }

    public static Table read(Path file) throws IOException {
        Table table = new Table();
        for (String line : Files.readAllLines(file)) {
            String[] cells = line.split("\t");
            if (line.startsWith("#") || cells.length < 4 || cells[3].equals("value")) {
                continue;
            }
            table.add(cells[0], cells[1], cells[2], Double.parseDouble(cells[3]));
        }
        return table;
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
