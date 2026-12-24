package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.poi.planner.data.Category;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Zone;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class RoomTest {
    private static final int PLACES = 10_000;

    @Test
    void towersKeepEveryRule() {
        check("keep");
    }

    @Test
    void palacesKeepEveryRule() {
        check("palace");
    }

    @Test
    void cryptsKeepEveryRule() {
        check("crypt");
    }

    private static void check(String name) {
        Recipe recipe = Samples.recipe(name);
        TreeMap<String, Integer> failures = new TreeMap<>();
        int[] runs = {0};
        RoomStep rooms = new RoomStep();
        Step counting =
                new Step() {
                    @Override
                    public String name() {
                        return rooms.name();
                    }

                    @Override
                    public Set<Key<?>> inputs() {
                        return rooms.inputs();
                    }

                    @Override
                    public Set<Key<?>> outputs() {
                        return rooms.outputs();
                    }

                    @Override
                    public java.util.Optional<String> run(StepContext context) {
                        runs[0]++;
                        var failure = rooms.run(context);
                        failure.ifPresent(why -> failures.merge(why, 1, Integer::sum));
                        return failure;
                    }
                };
        Planner planner = Planner.standard().replace(RoomStep.NAME, counting);
        TreeMap<String, Integer> placed = new TreeMap<>();
        int none = 0;
        long start = System.nanoTime();
        for (long seed = 0; seed < PLACES; seed++) {
            Planner.Result result = planner.plan(recipe, Examples.SITE, seed);
            if (result.plan().isEmpty()) {
                none++;
                continue;
            }
            RoomMap map = result.plan().get().map();
            obeys(recipe, map);
            map.spots().stream()
                    .map(spot -> spot.room().orElseThrow().replace("samples:", ""))
                    .distinct()
                    .forEach(room -> placed.merge(room, 1, Integer::sum));
        }
        System.out.printf(
                "%s: %d places in %d ms, %d without a plan, %d of %d attempts failed %s, with %s%n",
                name,
                PLACES,
                (System.nanoTime() - start) / 1_000_000,
                none,
                runs[0] - (PLACES - none),
                runs[0],
                failures,
                placed);
        assertTrue(none <= PLACES / 200, none + " places without a plan: " + failures);
        // Every room of the recipe turns up.
        assertEquals(recipe.rooms().size(), placed.size(), placed.toString());
    }

    /**
     * Checks every rule again, from the files' own words and without the code that the placement
     * uses to ask them.
     */
    private static void obeys(Recipe recipe, RoomMap map) {
        List<SpotFacts> facts = MapFacts.of(map);
        String text = MapText.draw(map);
        List<String> rooms = map.spots().stream().map(spot -> spot.room().orElseThrow()).toList();
        for (int spot = 0; spot < rooms.size(); spot++) {
            String id = rooms.get(spot);
            RoomType room = recipe.rooms().get(id);
            SpotFacts fact = facts.get(spot);
            assertTrue(fact.doors() <= room.maxDoors(), id + " has too many doors\n" + text);
            for (Rule rule : rulesOf(recipe, id)) {
                assertTrue(
                        holds(map, facts, rooms, spot, rule.name(), rule.value()),
                        "spot " + spot + " " + id + " breaks " + rule + "\n" + text);
            }
            Category category = room.category();
            if (category == Category.CEREMONIAL
                    || category == Category.TREASURE
                    || category == Category.SACRED
                    || category == Category.PRISON) {
                assertTrue(fact.zone() != Zone.ENTRANCE, id + " at the entrance\n" + text);
            }
            if (category == Category.ENTRANCE) {
                assertEquals(map.entrance(), spot, text);
            }
            if (category == Category.SECRET) {
                assertTrue(fact.hidden(), id + " in plain sight\n" + text);
            }
            if (category == Category.LIVING
                    || category == Category.TREASURE
                    || category == Category.PRISON) {
                int here = spot;
                assertTrue(
                        facts.stream()
                                .noneMatch(other ->
                                        other.zone() == Zone.PUBLIC
                                                && other.passesThrough().contains(here)),
                        "people walk through " + id + "\n" + text);
            }
        }
        RoomCounts.needed(recipe.purpose(), recipe.rooms())
                .forEach((id, count) -> {
                    long seen =
                            facts.stream()
                                    .filter(fact -> !fact.hidden())
                                    .filter(fact -> rooms.get(fact.spot()).equals(id))
                                    .count();
                    assertTrue(seen >= count, id + " is missing or hidden\n" + text);
                });
        recipe.rooms()
                .forEach((id, room) ->
                        assertTrue(
                                rooms.stream().filter(id::equals).count() <= room.count().max(),
                                "too many " + id + "\n" + text));
    }

    private static List<Rule> rulesOf(Recipe recipe, String id) {
        List<Rule> rules = new ArrayList<>(recipe.rooms().get(id).requires());
        recipe.purpose().rules().stream()
                .filter(added -> added.rooms().contains(id))
                .forEach(added -> rules.addAll(added.requires()));
        return rules;
    }

    private static boolean holds(
            RoomMap map,
            List<SpotFacts> facts,
            List<String> rooms,
            int spot,
            String name,
            JsonElement value) {
        SpotFacts fact = facts.get(spot);
        return switch (name) {
            case "zone" ->
                    value.getAsJsonArray()
                            .asList()
                            .contains(
                                    JsonParser.parseString(
                                            '"'
                                                    + fact.zone().name().toLowerCase(Locale.ROOT)
                                                    + '"'));
            case "depth" -> {
                JsonObject range = value.getAsJsonObject();
                yield !range.has("min") || fact.depth() >= range.get("min").getAsDouble();
            }
            case "rooms_from_entrance" ->
                    fact.roomsFromEntrance() >= value.getAsJsonObject().get("min").getAsInt();
            case "dead_end" -> fact.neighbors().size() == 1 == value.getAsBoolean();
            case "end_of_main_route" -> spot == map.goal();
            case "passed_through" ->
                    facts.stream().anyMatch(other -> other.passesThrough().contains(spot))
                            == value.getAsBoolean();
            case "next_to" ->
                    fact.neighbors().stream().anyMatch(other -> named(value, rooms.get(other)));
            case "not_next_to" ->
                    fact.neighbors().stream().noneMatch(other -> named(value, rooms.get(other)));
            case "after" ->
                    facts.stream()
                            .anyMatch(other ->
                                    other.roomsFromEntrance() < fact.roomsFromEntrance()
                                            && named(value, rooms.get(other.spot())));
            case "reached_through" ->
                    !reaches(map, map.entrance(), spot, at -> named(value, rooms.get(at)), 999);
            case "not_reached_through" ->
                    reaches(map, map.entrance(), spot, at -> named(value, rooms.get(at)), 999);
            case "near" -> {
                JsonObject near = value.getAsJsonObject();
                int max = near.get("max").getAsInt();
                yield facts.stream()
                        .anyMatch(other ->
                                other.spot() != spot
                                        && named(near.get("rooms"), rooms.get(other.spot()))
                                        && reaches(map, spot, other.spot(), at -> false, max));
            }
            default -> throw new AssertionError("The test doesn't know " + name);
        };
    }

    private static boolean named(JsonElement names, String room) {
        return names.getAsJsonArray().asList().stream()
                .map(JsonElement::getAsString)
                .anyMatch(name ->
                        name.startsWith("#")
                                ? Samples.TAGS.get(name.substring(1)).contains(room)
                                : name.equals(room));
    }

    /** Whether one spot reaches another within so many steps, never leaving an avoided one. */
    private static boolean reaches(
            RoomMap map, int from, int to, Predicate<Integer> avoided, int steps) {
        List<RoomMap.Connection> ways = MapFacts.ways(map);
        Set<Integer> reached = new HashSet<>(Set.of(from));
        Set<Integer> edge = Set.of(from);
        for (int step = 0; step < steps && !edge.isEmpty() && !reached.contains(to); step++) {
            Set<Integer> next = new HashSet<>();
            for (RoomMap.Connection way : ways) {
                for (int[] end : new int[][] {{way.from(), way.to()}, {way.to(), way.from()}}) {
                    if (edge.contains(end[0]) && !avoided.test(end[0]) && reached.add(end[1])) {
                        next.add(end[1]);
                    }
                }
            }
            edge = next;
        }
        return reached.contains(to);
    }

    private static RoomType room(String json) {
        return Examples.read(RoomType.CODEC, JsonParser.parseString(json));
    }

    private static Purpose purpose(String rooms, int min, int max) {
        return Examples.read(
                Purpose.CODEC,
                JsonParser.parseString(
                        """
                        {"rooms": %s, "shape": "slop_poi:line",
                         "room_count": {"min": %d, "max": %d},
                         "route_length": {"min": 3, "max": 5}, "branches": {"min": 0, "max": 2}}
                        """
                                .formatted(rooms, min, max)));
    }

    private static Catalog with(Purpose purpose, Map<String, RoomType> more) {
        Map<String, RoomType> rooms = new LinkedHashMap<>(Samples.rooms());
        rooms.putAll(more);
        return Samples.catalog(Map.of("samples:place", purpose), rooms);
    }

    @Test
    void aThroneRoomIsNeverAtTheEntranceAlsoWhenOnlyItWouldFitThere() {
        // Without its own rules, so that only its category keeps it out.
        Map<String, RoomType> rooms =
                Map.of(
                        "samples:throne", room("{\"category\": \"ceremonial\"}"),
                        "samples:hall",
                                room(
                                        """
                                        {"category": "passage",
                                         "requires": [{"zone": ["public", "private", "core"]}]}
                                        """));
        Purpose purpose =
                purpose(
                        """
                        {"required": [{"id": "samples:throne"}],
                         "optional": [{"id": "samples:hall"}]}
                        """,
                        3,
                        5);
        Recipe recipe = with(purpose, rooms).recipe("samples:place").orElseThrow();
        for (long seed = 0; seed < 100; seed++) {
            Planner.Result result = Planner.standard().plan(recipe, Examples.SITE, seed);
            assertTrue(result.plan().isEmpty(), "Something went to the entrance");
            assertTrue(result.reason().startsWith("rooms: "), result.reason());
            assertTrue(result.reason().contains("not_at_entrance"), result.reason());
        }
    }

    @Test
    void anUnsolvableRecipeEndsQuicklyAndSaysWhichRoomAndRule() {
        // Two rooms that both want to be the end of the way, in a big place full of choice.
        Map<String, RoomType> rooms =
                Map.of(
                        "samples:a",
                        room(
                                "{\"category\": \"passage\", \"requires\": [{\"end_of_main_route\": true}]}"),
                        "samples:b",
                        room(
                                "{\"category\": \"passage\", \"requires\": [{\"end_of_main_route\": true}]}"));
        Purpose purpose =
                purpose(
                        """
                        {"required": [{"id": "samples:a"}, {"id": "samples:b"}],
                         "optional": [{"id": "samples:storeroom"}]}
                        """,
                        6,
                        7);
        Recipe recipe = with(purpose, rooms).recipe("samples:place").orElseThrow();
        long start = System.nanoTime();
        Planner.Result result = Planner.standard().plan(recipe, Examples.SITE, 1);
        assertTrue(System.nanoTime() - start < 10_000_000_000L);
        assertTrue(result.plan().isEmpty());
        assertTrue(result.reason().contains("samples:"), result.reason());

        // Rules that only fail once several rooms stand, so that the search has to try.
        Map<String, RoomType> picky =
                Map.of(
                        "samples:a",
                        room(
                                """
                                {"category": "passage", "count": {"min": 4},
                                 "requires": [{"not_next_to": ["samples:a", "samples:storeroom"]}]}
                                """));
        Recipe hard =
                with(
                                purpose(
                                        "{\"optional\": [{\"id\": \"samples:storeroom\"}, {\"id\": \"samples:a\"}]}",
                                        6,
                                        7),
                                picky)
                        .recipe("samples:place")
                        .orElseThrow();
        start = System.nanoTime();
        Planner.Result none = Planner.standard().plan(hard, Examples.SITE, 1);
        assertTrue(System.nanoTime() - start < 20_000_000_000L);
        assertTrue(none.plan().isEmpty());
        assertTrue(none.reason().contains("not_next_to"), none.reason());
    }

    @Test
    void mistakesThatShowWhenTheFilesAreLoaded() {
        Catalog missing =
                with(
                        purpose(
                                """
                                {"required": [{"id": "samples:pantry"}],
                                 "optional": [{"id": "samples:storeroom"}]}
                                """,
                                4,
                                6),
                        Map.of());
        assertTrue(missing.recipes().isEmpty());
        assertTrue(
                missing.problems().get(0).message().contains("the purpose has none of"),
                missing.problems().toString());

        Catalog contradicting =
                with(
                        purpose(
                                """
                                {"optional": [{"id": "samples:storeroom"}, {"id": "samples:odd"}]}
                                """,
                                4,
                                6),
                        Map.of(
                                "samples:odd",
                                room(
                                        "{\"category\": \"treasure\", \"requires\": [{\"zone\": [\"entrance\"]}]}")));
        assertEquals(
                Set.of("samples:storeroom"),
                contradicting.recipe("samples:place").orElseThrow().rooms().keySet());
        assertTrue(
                contradicting.problems().get(0).message().contains("its rules leave no zone"),
                contradicting.problems().toString());

        // Lifting the category's rule by name is what allows it.
        RoomType lifted =
                room(
                        """
                        {"category": "treasure", "lifts": ["not_at_entrance"],
                         "requires": [{"zone": ["entrance"]}]}
                        """);
        assertEquals(
                List.of(),
                with(
                                purpose(
                                        "{\"optional\": [{\"id\": \"samples:storeroom\"}, {\"id\": \"samples:odd\"}]}",
                                        4,
                                        6),
                                Map.of("samples:odd", lifted))
                        .problems());
    }

    @Test
    void unknownConditionsAndWrongValuesAreMistakesOfTheFile() {
        for (String[] spoilt :
                new String[][] {
                    {"{\"zon\": [\"core\"]}", "requires: there is no condition zon, only after"},
                    {"{\"zone\": [\"cellar\"]}", "requires: zone: "},
                    {"{\"dead_end\": 3}", "requires: dead_end: "},
                    {"{\"near\": {\"rooms\": [\"a:b\"], \"far\": 1}}", "unknown field: far"},
                    {"{}", "a rule without a condition"}
                }) {
            var error =
                    RoomType.CODEC
                            .parse(
                                    com.mojang.serialization.JsonOps.INSTANCE,
                                    JsonParser.parseString(
                                            "{\"category\": \"living\", \"requires\": [%s]}"
                                                    .formatted(spoilt[0])))
                            .error();
            assertTrue(error.isPresent(), spoilt[0]);
            assertTrue(error.get().message().contains(spoilt[1]), error.get().message());
        }
    }

    @Test
    void aRoomWithNothingButACategoryEndsUpSomewhereSensible() {
        for (Category category : Category.values()) {
            String name = category.name().toLowerCase(Locale.ROOT);
            Map<String, Purpose> purposes = Samples.purposes();
            // The entrance is one spot, so a new entrance room needs the gate's place to be open.
            if (category == Category.ENTRANCE) {
                Purpose crypt = purposes.get("samples:crypt");
                List<Purpose.Needed> required = new ArrayList<>(crypt.rooms().required());
                required.removeIf(needed -> needed.id().equals("samples:gate"));
                purposes.put(
                        "samples:crypt",
                        new Purpose(
                                new Purpose.Rooms(
                                        required, crypt.rooms().optional(), crypt.rooms().rare()),
                                crypt.shape(),
                                crypt.roomCount(),
                                crypt.routeLength(),
                                crypt.branches(),
                                crypt.loops(),
                                crypt.rules()));
            }
            Map<String, RoomType> rooms = new LinkedHashMap<>(Samples.rooms());
            rooms.put(
                    "samples:new",
                    room(
                            "{\"category\": \"%s\", \"joins\": [{\"purpose\": \"samples:crypt\", \"weight\": 3}]}"
                                    .formatted(name)));
            Recipe recipe = Samples.catalog(purposes, rooms).recipe("samples:crypt").orElseThrow();
            int found = 0;
            for (long seed = 0; seed < 300; seed++) {
                var plan = Planner.standard().plan(recipe, Examples.SITE, seed).plan();
                if (plan.isPresent()) {
                    obeys(recipe, plan.get().map());
                    found +=
                            plan.get().map().spots().stream()
                                            .anyMatch(s ->
                                                    s.room().orElseThrow().equals("samples:new"))
                                    ? 1
                                    : 0;
                }
            }
            assertTrue(found > 20, name + " turns up only " + found + " times in 300");
        }
    }

    @Test
    void preferredSpotsAreChosenMoreOften() {
        double[] share = new double[2];
        for (int preferring = 0; preferring < 2; preferring++) {
            String prefers = preferring == 1 ? "[{\"dead_end\": true, \"weight\": 6}]" : "[]";
            Map<String, RoomType> rooms =
                    Map.of(
                            "samples:a",
                            room("{\"category\": \"passage\", \"prefers\": " + prefers + "}"));
            Recipe recipe =
                    with(
                                    purpose(
                                            "{\"required\": [{\"id\": \"samples:a\"}], \"optional\": [{\"id\": \"samples:storeroom\"}]}",
                                            5,
                                            7),
                                    rooms)
                            .recipe("samples:place")
                            .orElseThrow();
            for (long seed = 0; seed < 2000; seed++) {
                RoomMap map =
                        Planner.standard()
                                .plan(recipe, Examples.SITE, seed)
                                .plan()
                                .orElseThrow()
                                .map();
                SpotFacts chosen =
                        MapFacts.of(map).stream()
                                .filter(fact ->
                                        map.spots()
                                                .get(fact.spot())
                                                .room()
                                                .orElseThrow()
                                                .equals("samples:a"))
                                .findFirst()
                                .orElseThrow();
                share[preferring] += chosen.deadEnd() ? 1 / 2000.0 : 0;
            }
        }
        System.out.printf(
                "dead ends: %.2f without the preference, %.2f with it%n", share[0], share[1]);
        assertTrue(share[1] > share[0] + 0.2, share[0] + " and " + share[1]);
    }

    /** Prints a place of each recipe with the reasons, to look at. */
    @Test
    void examplePictures() {
        for (String name : Samples.names()) {
            Recipe recipe = Samples.recipe(name);
            RoomMap map =
                    Planner.standard().plan(recipe, Examples.SITE, 3).plan().orElseThrow().map();
            System.out.println(name + ", seed 3\n" + MapText.draw(map));
            String why = RoomText.explain(recipe, map);
            assertTrue(why.contains("rules: "), why);
            System.out.println(why);
        }
    }
}
