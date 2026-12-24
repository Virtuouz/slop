package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Zone;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Works out the {@link SpotFacts} of a map. */
public final class MapFacts {
    private static final double PRIVATE_DEPTH = 0.4;
    private static final double CORE_DEPTH = 0.7;

    private MapFacts() {}

    /** One for every spot, at the position of its id. The map must connect all of them. */
    public static List<SpotFacts> of(RoomMap map) {
        int spots = map.spots().size();
        List<RoomMap.Connection> all = map.connections();
        List<RoomMap.Connection> ways = ways(map);
        int[] seen = distances(spots, seen(map), map.entrance(), -1);
        int[] distance = distances(spots, ways, map.entrance(), -1);
        int[] unlocked =
                distances(
                        spots,
                        ways.stream().filter(way -> way.mark() != RoomMap.Mark.LOCKED).toList(),
                        map.entrance(),
                        -1);

        List<Set<Integer>> through = new ArrayList<>();
        List<List<Integer>> neighbors = new ArrayList<>();
        for (int spot = 0; spot < spots; spot++) {
            through.add(new TreeSet<>());
            neighbors.add(new ArrayList<>());
        }
        // A spot is on every way to another if that one can't be reached without it.
        for (int without = 0; without < spots; without++) {
            int[] left = distances(spots, ways, map.entrance(), without);
            for (int spot = 0; spot < spots; spot++) {
                if (spot != without && left[spot] < 0) {
                    through.get(spot).add(without);
                }
            }
        }
        BitSet inLoop = new BitSet();
        for (RoomMap.Connection way : all) {
            neighbors.get(way.from()).add(way.to());
            neighbors.get(way.to()).add(way.from());
            // Part of a loop if its ends stay connected without it.
            List<RoomMap.Connection> others = all.stream().filter(other -> other != way).toList();
            if (distances(spots, others, way.from(), -1)[way.to()] >= 0) {
                inLoop.set(way.from());
                inLoop.set(way.to());
            }
        }

        List<SpotFacts> facts = new ArrayList<>();
        for (int spot = 0; spot < spots; spot++) {
            double depth = Math.min(1, distance[spot] / (double) Math.max(1, distance[map.goal()]));
            // Deep alone isn't enough for the heart of a place: the end of a side branch is far
            // from the entrance too.
            boolean nearGoal = map.route().contains(spot) || nextTo(map, spot, map.goal());
            Zone zone =
                    spot == map.entrance()
                            ? Zone.ENTRANCE
                            : depth >= CORE_DEPTH && nearGoal
                                    ? Zone.CORE
                                    : depth >= PRIVATE_DEPTH ? Zone.PRIVATE : Zone.PUBLIC;
            Collections.sort(neighbors.get(spot));
            facts.add(
                    new SpotFacts(
                            spot,
                            zone,
                            depth,
                            distance[spot],
                            Collections.unmodifiableSet(through.get(spot)),
                            map.route().contains(spot),
                            spot != map.entrance() && neighbors.get(spot).size() == 1,
                            inLoop.get(spot),
                            unlocked[spot] < 0,
                            seen[spot] < 0,
                            List.copyOf(neighbors.get(spot))));
        }
        return List.copyOf(facts);
    }

    /** The open and locked connections. */
    private static List<RoomMap.Connection> seen(RoomMap map) {
        return map.connections().stream()
                .filter(way -> way.mark() == RoomMap.Mark.OPEN || way.mark() == RoomMap.Mark.LOCKED)
                .toList();
    }

    /** What anyone sees, and the hidden ways into what that doesn't reach. */
    static List<RoomMap.Connection> ways(RoomMap map) {
        List<RoomMap.Connection> ways = new ArrayList<>(seen(map));
        int[] reached = distances(map.spots().size(), ways, map.entrance(), -1);
        map.connections().stream()
                .filter(way -> way.mark() == RoomMap.Mark.SECRET)
                .filter(way -> reached[way.from()] < 0 || reached[way.to()] < 0)
                .forEach(ways::add);
        return ways;
    }

    /** Connected by anything but a shortcut. */
    private static boolean nextTo(RoomMap map, int a, int b) {
        return map.connections().stream()
                .anyMatch(way ->
                        way.mark() != RoomMap.Mark.SHORTCUT
                                && (way.from() == a && way.to() == b
                                        || way.from() == b && way.to() == a));
    }

    /** Steps from a spot to every other, both ways along each connection; -1 if there is no way. */
    static int[] distances(int spots, List<RoomMap.Connection> ways, int start, int without) {
        int[] distance = new int[spots];
        Arrays.fill(distance, -1);
        if (start == without) {
            return distance;
        }
        distance[start] = 0;
        Deque<Integer> next = new ArrayDeque<>(List.of(start));
        while (!next.isEmpty()) {
            int spot = next.remove();
            for (RoomMap.Connection way : ways) {
                int other = way.from() == spot ? way.to() : way.to() == spot ? way.from() : without;
                if (other != without && distance[other] < 0) {
                    distance[other] = distance[spot] + 1;
                    next.add(other);
                }
            }
        }
        return distance;
    }
}
