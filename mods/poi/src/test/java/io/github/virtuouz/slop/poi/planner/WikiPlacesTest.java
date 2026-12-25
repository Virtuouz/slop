package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Writes one plan of each sample place to {@code wiki/facts/places.json}, from which the wiki draws
 * its floor plans. The wiki is built without Java, so the file is committed.
 */
class WikiPlacesTest {
    // Tests run in build/run/test.
    private static final Path FILE = Path.of("../../../../../wiki/facts/places.json");

    /** The first seeds that show much on little space. */
    private static final Map<String, Long> SEEDS =
            new TreeMap<>(Map.of("keep", 3L, "palace", 2L, "crypt", 2L));

    @Test
    void wikiPlacesAreUpToDate() throws IOException {
        JsonArray places = new JsonArray();
        SEEDS.forEach((name, seed) -> places.add(place(name, seed)));
        String now =
                new GsonBuilder()
                                .disableHtmlEscaping()
                                .create()
                                .toJson(places)
                                // A line for each room and door keeps changes readable.
                                .replace("},{", "},\n{")
                        + "\n";
        String before = Files.exists(FILE) ? Files.readString(FILE) : "";
        if (!now.equals(before)) {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, now);
        }
        assertEquals(before, now, "wiki/facts/places.json was old. It is new now: commit it");
    }

    private static JsonObject place(String name, long seed) {
        Recipe recipe = Samples.recipe(name);
        Plan plan =
                Planner.standard()
                        .plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed)
                        .plan()
                        .orElseThrow();
        JsonObject place = new JsonObject();
        place.addProperty("name", name);
        place.addProperty("seed", seed);
        List<SpotFacts> facts = MapFacts.of(plan.map());
        JsonArray rooms = new JsonArray();
        for (Room room : plan.rooms()) {
            SpotFacts fact = facts.get(room.spot());
            JsonObject one = box(room.box());
            one.addProperty("spot", room.spot());
            one.addProperty(
                    "room",
                    plan.map().spots().get(room.spot()).room().orElseThrow().replaceAll(".*:", ""));
            one.addProperty("floor", room.floor());
            one.addProperty("zone", word(fact.zone()));
            one.addProperty("steps", fact.roomsFromEntrance());
            // The engine's own words, as /slop_poi explain says them.
            JsonArray why = new JsonArray();
            Explain.room(recipe, plan, room.spot()).forEach(why::add);
            one.add("why", why);
            rooms.add(one);
        }
        place.add("rooms", rooms);
        JsonArray route = new JsonArray();
        plan.map().route().forEach(route::add);
        place.add("route", route);
        JsonArray ways = new JsonArray();
        for (RoomMap.Connection way : plan.map().connections()) {
            JsonObject one = new JsonObject();
            one.addProperty("from", way.from());
            one.addProperty("to", way.to());
            one.addProperty("mark", word(way.mark()));
            way.key().ifPresent(key -> one.addProperty("key", key));
            ways.add(one);
        }
        place.add("ways", ways);
        JsonArray doors = new JsonArray();
        for (Door door : plan.doors()) {
            JsonObject one = box(door.box());
            one.addProperty("mark", word(door.mark()));
            JsonArray passage = new JsonArray();
            door.passage().forEach(box -> passage.add(box(box)));
            one.add("passage", passage);
            doors.add(one);
        }
        place.add("doors", doors);
        JsonArray stairs = new JsonArray();
        for (Stairs flight : plan.stairs()) {
            JsonObject one = box(flight.box());
            one.addProperty("kind", flight.kind());
            stairs.add(one);
        }
        place.add("stairs", stairs);
        JsonArray openings = new JsonArray();
        for (Opening opening : plan.openings()) {
            JsonObject one = box(opening.box());
            one.addProperty("kind", opening.kind());
            openings.add(one);
        }
        place.add("openings", openings);
        JsonArray volumes = new JsonArray();
        for (Volume volume : plan.volumes()) {
            volumes.add(box(volume.box()));
        }
        place.add("volumes", volumes);
        return place;
    }

    private static String word(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** Its corner and size: x to the east, y up, z to the south. */
    private static JsonObject box(Box box) {
        JsonArray numbers = new JsonArray();
        for (int number :
                new int[] {
                    box.from().x(), box.from().y(), box.from().z(),
                    box.width(), box.height(), box.length()
                }) {
            numbers.add(number);
        }
        JsonObject one = new JsonObject();
        one.add("box", numbers);
        return one;
    }
}
