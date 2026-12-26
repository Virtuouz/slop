package io.github.virtuouz.slop.biomes.assemble;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;

/**
 * One order for everything that grows, for all our biomes. The game makes a single list out of what
 * the biomes of a dimension list, and stops with "Feature order cycle found" if one has a before b
 * and another b before a.
 *
 * <p>Within each step the order fits every biome that isn't ours. What none of them lists comes
 * last, by id. Biomes that list any part of one common order can never contradict each other.
 *
 * @param <F> the feature. Those that are equal are one to the game, whatever their ids.
 */
public final class GrowthOrder<F> {
    /** Two features that other biomes list in both orders. */
    public record Conflict<F>(F first, F second) {}

    private final List<Map<F, Integer>> places = new ArrayList<>();
    private final Set<Conflict<F>> conflicts = new LinkedHashSet<>();
    private final Comparator<F> byId;

    /**
     * @param biomes the features of the other biomes by step, the ones to follow first in front
     */
    public GrowthOrder(Collection<List<List<F>>> biomes, Function<F, String> id) {
        byId = Comparator.comparing(id);
        int steps = biomes.stream().mapToInt(List::size).max().orElse(0);
        for (int step = 0; step < steps; step++) {
            Map<F, Set<F>> after = new LinkedHashMap<>();
            for (List<List<F>> biome : biomes) {
                if (step < biome.size()) {
                    add(after, biome.get(step));
                }
            }
            places.add(sorted(after));
        }
    }

    private void add(Map<F, Set<F>> after, List<F> features) {
        F before = null;
        for (F feature : features) {
            after.computeIfAbsent(feature, f -> new LinkedHashSet<>());
            if (before != null && !after.get(before).contains(feature)) {
                if (leads(after, feature, before)) {
                    conflicts.add(new Conflict<>(before, feature));
                } else {
                    after.get(before).add(feature);
                }
            }
            before = feature;
        }
    }

    private static <F> boolean leads(Map<F, Set<F>> after, F from, F to) {
        Set<F> seen = new HashSet<>(Set.of(from));
        Deque<F> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            F next = open.pop();
            if (next.equals(to)) {
                return true;
            }
            after.get(next).stream().filter(seen::add).forEach(open::push);
        }
        return false;
    }

    /** Of those that may come next, the first by id, so the order is the same at every start. */
    private Map<F, Integer> sorted(Map<F, Set<F>> after) {
        Map<F, Integer> waiting = new HashMap<>();
        after.values().forEach(next -> next.forEach(f -> waiting.merge(f, 1, Integer::sum)));
        PriorityQueue<F> ready = new PriorityQueue<>(byId);
        after.keySet().stream().filter(f -> !waiting.containsKey(f)).forEach(ready::add);
        Map<F, Integer> sorted = new HashMap<>();
        while (!ready.isEmpty()) {
            F feature = ready.poll();
            sorted.put(feature, sorted.size());
            for (F next : after.get(feature)) {
                if (waiting.merge(next, -1, Integer::sum) == 0) {
                    ready.add(next);
                }
            }
        }
        return sorted;
    }

    /** The features in the order that all our biomes share, each only once. */
    public List<F> sort(int step, Collection<F> features) {
        Map<F, Integer> known = step < places.size() ? places.get(step) : Map.of();
        return features.stream()
                .distinct()
                .sorted(
                        Comparator.<F>comparingInt(f -> known.getOrDefault(f, Integer.MAX_VALUE))
                                .thenComparing(byId))
                .toList();
    }

    /** What the other biomes don't agree on. Together, some of them would stop the game anyway. */
    public Set<Conflict<F>> conflicts() {
        return conflicts;
    }
}
