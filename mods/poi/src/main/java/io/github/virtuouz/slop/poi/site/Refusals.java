package io.github.virtuouz.slop.poi.site;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Why land was turned down since the server started, as land is made on many threads at once. */
public final class Refusals {
    private static final String FOUND = "";
    private static final int REASONS = 4;

    private static final Map<String, Map<String, LongAdder>> COUNTS = new ConcurrentHashMap<>();

    private Refusals() {}

    public static void count(String id, SiteFinder.Result result) {
        String why = result.found().isPresent() ? FOUND : result.reason();
        // The same reason with other numbers in it is the same reason.
        COUNTS.computeIfAbsent(id, key -> new ConcurrentHashMap<>())
                .computeIfAbsent(why.replaceAll("-?[0-9]+", "#"), key -> new LongAdder())
                .increment();
    }

    /** One line for each kind of place that was tried, with the reasons met most. */
    public static List<String> lines() {
        return new TreeMap<>(COUNTS)
                .entrySet().stream().map(e -> line(e.getKey(), e.getValue())).toList();
    }

    private static String line(String id, Map<String, LongAdder> counts) {
        long all = counts.values().stream().mapToLong(LongAdder::sum).sum();
        LongAdder found = counts.get(FOUND);
        StringBuilder line = new StringBuilder(id);
        line.append(": ").append(found == null ? 0 : found.sum()).append(" of ").append(all);
        line.append(" spots will do");
        counts.entrySet().stream()
                .filter(e -> !e.getKey().equals(FOUND))
                .sorted(Comparator.comparingLong(e -> -e.getValue().sum()))
                .limit(REASONS)
                .forEach(e ->
                        line.append("; ")
                                .append(e.getKey())
                                .append(" ")
                                .append(e.getValue().sum()));
        return line.toString();
    }
}
