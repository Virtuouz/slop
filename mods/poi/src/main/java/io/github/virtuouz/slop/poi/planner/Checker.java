package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Tries every recipe with many seeds and says what is wrong with the files. */
public final class Checker {
    /** A recipe without a plan for more of its seeds than this share is said to fail often. */
    private static final double OFTEN = 0.1;

    private static final int REASONS = 3;

    private Checker() {}

    /**
     * @param problems what was wrong when the files were read, rules that contradict each other
     *     among them
     * @param plans how many to try for each recipe
     * @param stopped asked between plans
     */
    public static List<String> check(
            Planner planner,
            Catalog catalog,
            List<Catalog.Problem> problems,
            int plans,
            BooleanSupplier stopped) {
        List<String> report = new ArrayList<>();
        report.add(
                problems.isEmpty()
                        ? "All files were read and fit together."
                        : problems.size() + " problems with the files:");
        problems.forEach(problem -> report.add("  " + problem.describe()));
        if (catalog.recipes().isEmpty()) {
            report.add("No place can be built.");
            return report;
        }
        int clean = 0;
        for (Recipe recipe : catalog.recipes().values()) {
            if (stopped.getAsBoolean()) {
                report.add("Stopped before the end.");
                return report;
            }
            List<String> found = check(planner, recipe, plans, stopped);
            if (found.isEmpty()) {
                clean++;
            }
            report.addAll(found);
        }
        report.add(
                "Tried "
                        + plans
                        + " plans for each of "
                        + catalog.recipes().size()
                        + " places; "
                        + clean
                        + " had nothing to report.");
        return report;
    }

    private static List<String> check(
            Planner planner, Recipe recipe, int plans, BooleanSupplier stopped) {
        Map<String, Integer> reasons = new LinkedHashMap<>();
        Map<String, Long> firstSeed = new LinkedHashMap<>();
        Set<String> seen = new LinkedHashSet<>();
        int tried = 0;
        int failed = 0;
        for (long seed = 0; seed < plans && !stopped.getAsBoolean(); seed++) {
            tried++;
            String reason;
            try {
                Planner.Result result =
                        planner.plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed);
                if (result.plan().isPresent()) {
                    Plan plan = result.plan().get();
                    for (RoomMap.Spot spot : plan.map().spots()) {
                        spot.room().ifPresent(seen::add);
                    }
                    continue;
                }
                reason = result.reason();
            } catch (RuntimeException e) {
                reason = "crashed: " + e;
            }
            failed++;
            reasons.merge(reason, 1, Integer::sum);
            firstSeed.putIfAbsent(reason, seed);
        }
        List<String> found = new ArrayList<>();
        if (failed > tried * OFTEN) {
            found.add(
                    recipe.id()
                            + " often fails: no plan for "
                            + failed
                            + " of "
                            + tried
                            + " seeds. Most often:");
            reasons.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .limit(REASONS)
                    .forEach(e ->
                            found.add(
                                    "  "
                                            + e.getValue()
                                            + " times (first seed "
                                            + firstSeed.get(e.getKey())
                                            + "): "
                                            + e.getKey()));
        }
        // Without a single plan no room appears, which says nothing about the rooms.
        if (failed < tried) {
            for (String room : recipe.rooms().keySet()) {
                if (!seen.contains(room)) {
                    found.add(
                            recipe.id()
                                    + ": "
                                    + room
                                    + " never appeared in "
                                    + (tried - failed)
                                    + " plans.");
                }
            }
        }
        return found;
    }
}
