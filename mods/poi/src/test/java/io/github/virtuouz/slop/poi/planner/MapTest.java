package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Zone;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class MapTest {
    private static final int MAPS = 10_000;

    /** A place of one shape, as big as such a place gets. */
    private static Recipe recipe(
            String shape, IntRange rooms, IntRange route, IntRange branches, IntRange loops) {
        Recipe example = Examples.recipe();
        Purpose purpose =
                new Purpose(
                        new Purpose.Rooms(
                                List.of(new Purpose.Needed(Examples.id("hall"), 2)),
                                List.of(new Weighted(Examples.id("hall"), 1)),
                                List.of()),
                        "slop_poi:" + shape,
                        rooms,
                        route,
                        branches,
                        loops,
                        List.of());
        return new Recipe(
                example.id(),
                example.poi(),
                purpose,
                Examples.shape(shape),
                // Any number of doors, so that the shape alone decides them.
                Map.of(Examples.id("hall"), HALL),
                Map.of(),
                example.styles(),
                example.histories());
    }

    private static final RoomType HALL =
            Examples.read(
                    RoomType.CODEC,
                    JsonParser.parseString("{\"category\": \"passage\", \"max_doors\": 16}"));

    /** Rooms are another step's matter. */
    private static final Planner MAPS_ONLY = new Planner(List.of(new ThemeStep(), new MapStep()));

    private static IntRange range(int min, int max) {
        return new IntRange(min, max);
    }

    @Test
    void towersAreAlwaysSound() {
        check(recipe("line", range(3, 9), range(3, 7), range(0, 2), range(0, 1)));
    }

    @Test
    void outpostsAreAlwaysSound() {
        check(recipe("hub", range(7, 16), range(3, 5), range(2, 6), range(0, 2)));
    }

    @Test
    void cryptsAreAlwaysSound() {
        check(recipe("net", range(10, 24), range(5, 9), range(2, 6), range(1, 3)));
    }

    /** Counts how often the step gives up. */
    private static final class Counting implements Step {
        private final MapStep step = new MapStep();
        final TreeMap<String, Integer> failures = new TreeMap<>();
        int runs;

        @Override
        public String name() {
            return step.name();
        }

        @Override
        public Set<Key<?>> inputs() {
            return step.inputs();
        }

        @Override
        public Set<Key<?>> outputs() {
            return step.outputs();
        }

        @Override
        public Optional<String> run(StepContext context) {
            Optional<String> failure = step.run(context);
            runs++;
            failure.ifPresent(why -> failures.merge(why, 1, Integer::sum));
            return failure;
        }
    }

    private static void check(Recipe recipe) {
        Counting counting = new Counting();
        Planner planner = MAPS_ONLY.replace(MapStep.NAME, counting);
        TreeMap<RoomMap.Mark, Integer> marks = new TreeMap<>();
        Set<Integer> sizes = new HashSet<>();
        long start = System.nanoTime();
        for (long seed = 0; seed < MAPS; seed++) {
            Planner.Result result = planner.plan(recipe, Examples.SITE, seed);
            assertTrue(result.plan().isPresent(), "seed " + seed + ": " + result.reason());
            RoomMap map = result.plan().get().map();
            sound(recipe.purpose(), recipe.shape(), map);
            map.connections().forEach(way -> marks.merge(way.mark(), 1, Integer::sum));
            sizes.add(map.spots().size());
        }
        System.out.printf(
                "%s: %d maps in %d ms, %d of %d attempts failed %s, connections %s%n",
                recipe.purpose().shape(),
                MAPS,
                (System.nanoTime() - start) / 1_000_000,
                counting.runs - MAPS,
                counting.runs,
                counting.failures,
                marks);
        // Every kind of connection and every size turns up.
        assertEquals(RoomMap.Mark.values().length, marks.size(), marks.toString());
        IntRange rooms = recipe.purpose().roomCount();
        assertEquals(rooms.max() - rooms.min() + 1, sizes.size(), sizes.toString());
    }

    /** Checked here without the planner's own code for walking and measuring. */
    private static void sound(Purpose purpose, Shape shape, RoomMap map) {
        int spots = map.spots().size();
        String text = MapText.draw(map);
        within(purpose.roomCount(), spots, text);
        within(purpose.routeLength(), map.route().size(), text);
        within(purpose.loops(), map.connections().size() - (spots - 1), text);
        assertTrue(map.entrance() != map.goal(), text);
        Set<Set<Integer>> pairs = new HashSet<>();
        int[] doors = new int[spots];
        for (RoomMap.Connection way : map.connections()) {
            assertTrue(pairs.add(Set.of(way.from(), way.to())), text);
            doors[way.from()]++;
            doors[way.to()]++;
            assertEquals(way.mark() == RoomMap.Mark.LOCKED, way.key().isPresent(), text);
        }
        List<Integer> shortcutEnds =
                map.connections().stream()
                        .filter(way -> way.mark() == RoomMap.Mark.SHORTCUT)
                        .flatMap(way -> Stream.of(way.from(), way.to()))
                        .toList();
        assertEquals(Set.copyOf(shortcutEnds).size(), shortcutEnds.size(), text);
        int hubs = 0;
        for (int count : doors) {
            assertTrue(count <= Math.max(shape.doors(), shape.hubDoors()), text);
            hubs += count > shape.doors() ? 1 : 0;
        }
        // Hubs are added when the branches need them.
        assertTrue(hubs <= shape.hubs().max(), text);
        for (int i = 1; i < map.route().size(); i++) {
            assertTrue(pairs.contains(Set.of(map.route().get(i - 1), map.route().get(i))), text);
        }

        // Everything can be walked to, and the goal without finding anything hidden.
        assertEquals(spots, walk(map, true, null).size(), text);
        Set<Integer> found = walk(map, false, null);
        assertTrue(found.contains(map.goal()), text);
        for (RoomMap.Connection way : map.connections()) {
            if (way.mark() == RoomMap.Mark.LOCKED) {
                // With its own door shut for good the key is still there to be had.
                assertTrue(walk(map, false, way).contains(way.key().get()), text);
                // And the lock is not for show.
                assertTrue(!walk(map, false, way).contains(way.to()), text);
            }
        }

        List<SpotFacts> facts = MapFacts.of(map);
        int route = map.route().size();
        for (SpotFacts fact : facts) {
            assertTrue(fact.roomsFromEntrance() >= 0, text);
            assertTrue(fact.roomsFromEntrance() <= shape.maxDepth(), text);
            assertEquals(!found.contains(fact.spot()), fact.hidden(), text);
            if (fact.zone() == Zone.CORE && !fact.mainRoute()) {
                assertTrue(
                        map.connections().stream()
                                .anyMatch(way ->
                                        way.mark() != RoomMap.Mark.SHORTCUT
                                                && Set.of(way.from(), way.to())
                                                        .equals(Set.of(fact.spot(), map.goal()))),
                        text);
            }
        }
        assertEquals(route - 1, facts.get(map.goal()).roomsFromEntrance(), text);
        assertTrue(facts.stream().filter(fact -> !fact.hidden()).count() >= 2, text);
    }

    private static void within(IntRange range, int value, String text) {
        assertTrue(value >= range.min() && value <= range.max(), value + " not in " + range + text);
    }

    /** A player who walks through every door they can, again and again until nothing is new. */
    private static Set<Integer> walk(RoomMap map, boolean secrets, RoomMap.Connection shut) {
        Set<Integer> been = new HashSet<>(Set.of(map.entrance()));
        List<RoomMap.Connection> opened = new ArrayList<>();
        int before;
        do {
            before = been.size() + opened.size();
            for (RoomMap.Connection way : map.connections()) {
                if (way.equals(shut) || way.mark() == RoomMap.Mark.SECRET && !secrets) {
                    continue;
                }
                boolean opens =
                        switch (way.mark()) {
                            case OPEN, SECRET ->
                                    been.contains(way.from()) || been.contains(way.to());
                            case LOCKED ->
                                    been.contains(way.key().orElseThrow())
                                            && (been.contains(way.from())
                                                    || been.contains(way.to()));
                            case SHORTCUT -> been.contains(way.from());
                        };
                if (opens && !opened.contains(way)) {
                    opened.add(way);
                }
                if (opened.contains(way)
                        && (been.contains(way.from()) || been.contains(way.to()))) {
                    been.add(way.from());
                    been.add(way.to());
                }
            }
        } while (been.size() + opened.size() > before);
        return been;
    }

    private static RoomMap.Connection way(int from, int to, RoomMap.Mark mark) {
        return new RoomMap.Connection(from, to, mark, Optional.empty());
    }

    private static RoomMap map(List<Integer> route, int spots, RoomMap.Connection... ways) {
        List<RoomMap.Spot> all = new ArrayList<>();
        for (int i = 0; i < spots; i++) {
            all.add(new RoomMap.Spot(i, Optional.empty()));
        }
        return new RoomMap(all, List.of(ways), route);
    }

    /** A route of four with a key room, a hidden room and a shortcut from the goal back. */
    private static final RoomMap BY_HAND =
            map(
                    List.of(0, 1, 2, 3),
                    6,
                    way(0, 1, RoomMap.Mark.OPEN),
                    way(1, 2, RoomMap.Mark.OPEN),
                    new RoomMap.Connection(2, 3, RoomMap.Mark.LOCKED, Optional.of(4)),
                    way(1, 4, RoomMap.Mark.OPEN),
                    way(2, 5, RoomMap.Mark.SECRET),
                    way(3, 0, RoomMap.Mark.SHORTCUT));

    private static SpotFacts fact(
            int spot,
            Zone zone,
            double depth,
            int rooms,
            Set<Integer> through,
            String flags,
            Integer... neighbors) {
        return new SpotFacts(
                spot,
                zone,
                depth,
                rooms,
                through,
                flags.contains("route"),
                flags.contains("end"),
                flags.contains("loop"),
                flags.contains("locked"),
                flags.contains("hidden"),
                List.of(neighbors));
    }

    @Test
    void factsOfAMapByHand() {
        assertEquals(
                List.of(
                        fact(0, Zone.ENTRANCE, 0, 0, Set.of(), "route loop", 1, 3),
                        fact(1, Zone.PUBLIC, 1 / 3.0, 1, Set.of(0), "route loop", 0, 2, 4),
                        fact(2, Zone.PRIVATE, 2 / 3.0, 2, Set.of(0, 1), "route loop", 1, 3, 5),
                        fact(3, Zone.CORE, 1, 3, Set.of(0, 1, 2), "route loop locked", 0, 2),
                        fact(4, Zone.PRIVATE, 2 / 3.0, 2, Set.of(0, 1), "end", 1),
                        fact(5, Zone.PRIVATE, 1, 3, Set.of(0, 1, 2), "end hidden", 2)),
                MapFacts.of(BY_HAND));
    }

    @Test
    void aSecondWayLeavesNothingThatEveryWayPasses() {
        RoomMap ring =
                map(
                        List.of(0, 1, 3),
                        4,
                        way(0, 1, RoomMap.Mark.OPEN),
                        way(1, 3, RoomMap.Mark.OPEN),
                        way(0, 2, RoomMap.Mark.OPEN),
                        way(2, 3, RoomMap.Mark.OPEN));
        SpotFacts goal = MapFacts.of(ring).get(3);
        assertEquals(Set.of(0), goal.passesThrough());
        assertTrue(goal.inLoop() && !goal.deadEnd());
    }

    @Test
    void theTextPicture() {
        assertEquals(
                """
                0* entrance 0.00
                `- 1* public 0.33
                   |- 2* private 0.67
                   |  |- [locked, key in 4] 3* core 1.00
                   |  `- [hidden] 5 private 1.00
                   `- 4 private 0.67
                + 3 - 0 [shortcut from 3]
                """,
                MapText.draw(BY_HAND));
    }

    /** Prints a map of each shape, to look at. */
    @Test
    void examplePictures() {
        for (Recipe recipe :
                List.of(
                        recipe("line", range(6, 8), range(5, 6), range(1, 2), range(1, 1)),
                        recipe("hub", range(10, 12), range(4, 5), range(3, 5), range(1, 1)),
                        recipe("net", range(14, 16), range(6, 7), range(3, 5), range(2, 2)))) {
            RoomMap map = MAPS_ONLY.plan(recipe, Examples.SITE, 5).plan().orElseThrow().map();
            System.out.println(recipe.purpose().shape() + ", seed 5\n" + MapText.draw(map));
        }
    }
}
