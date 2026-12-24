package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class LayoutTest {
    private static final int LAYOUTS = 10_000;

    private static IntRange range(int min, int max) {
        return new IntRange(min, max);
    }

    /** A sample place on a site, with its real rooms. */
    private record Place(Recipe recipe, String kind, int width, int length, int height) {
        Site site(long seed) {
            return new Site(
                    kind, width, length, height, Facing.values()[(int) (seed % 4)], List.of());
        }
    }

    private static Place place(
            String sample, String kind, int side, int height, IntRange up, IntRange down) {
        return withFloors(Samples.recipe(sample), kind, side, height, up, down);
    }

    private static Place withFloors(
            Recipe example, String kind, int side, int height, IntRange up, IntRange down) {
        Poi poi =
                new Poi(
                        example.poi().purpose(),
                        example.poi().styles(),
                        example.poi().histories(),
                        SiteRules.of(kind),
                        new Size(range(7, side), range(7, side), range(5, height)),
                        1,
                        new Floors(up, down));
        Recipe recipe =
                new Recipe(
                        example.id(),
                        poi,
                        example.purpose(),
                        example.shape(),
                        example.rooms(),
                        example.roomTags(),
                        example.styles(),
                        example.histories());
        return new Place(recipe, kind, side, side, height);
    }

    private static final IntRange NONE = range(0, 0);

    @Test
    void upwardsIsAlwaysSound() {
        check("up", place("keep", "slop_poi:surface", 23, 48, range(2, 6), NONE));
    }

    @Test
    void downwardsIsAlwaysSound() {
        check("down", place("crypt", "slop_poi:underground", 48, 32, NONE, range(1, 3)));
    }

    @Test
    void flatIsAlwaysSound() {
        check("flat", place("palace", "slop_poi:surface", 48, 24, NONE, NONE));
    }

    @Test
    void aTowerWithACellarIsAlwaysSound() {
        check("mixed", place("keep", "slop_poi:surface", 33, 40, range(1, 3), range(1, 2)));
    }

    private static RoomType room(String json) {
        return Examples.read(RoomType.CODEC, JsonParser.parseString(json));
    }

    @Test
    void rulesAboutTheRoomItselfAreNeverBroken() {
        Map<String, RoomType> rooms = new LinkedHashMap<>(Samples.rooms());
        rooms.put(
                "samples:lookout",
                room(
                        """
                        {"category": "defense", "count": {"max": 1},
                         "requires": [{"end_of_main_route": true}, {"floor": {"min": 1}},
                           {"outer_wall": true}, {"height": {"min": 5}}]}
                        """));
        rooms.put(
                "samples:mess_hall",
                room(
                        """
                        {"category": "living", "count": {"max": 1},
                         "requires": [{"largest_room": true}, {"area": {"min": 35}}]}
                        """));
        rooms.put(
                "samples:pantry",
                room(
                        """
                        {"category": "storage", "count": {"max": 2},
                         "requires": [{"next_to": ["samples:kitchen"]}, {"area": {"max": 15}}]}
                        """));
        Recipe recipe =
                Samples.catalog(Samples.purposes(), rooms).recipe("samples:keep").orElseThrow();
        Place place = withFloors(recipe, "slop_poi:surface", 33, 48, range(2, 4), range(0, 1));
        int made = 0;
        for (long seed = 0; seed < 500; seed++) {
            var plan = Planner.standard().plan(place.recipe(), place.site(seed), seed).plan();
            if (plan.isEmpty()) {
                continue;
            }
            made++;
            LayoutCheck.sound(place.recipe(), place.site(seed), plan.get());
            int most =
                    plan.get().rooms().stream()
                            .mapToInt(r -> r.box().width() * r.box().length())
                            .max()
                            .orElseThrow();
            for (var laid : plan.get().rooms()) {
                String id = plan.get().map().spots().get(laid.spot()).room().orElseThrow();
                int area = laid.box().width() * laid.box().length();
                switch (id) {
                    case "samples:lookout" -> {
                        assertTrue(laid.floor() >= 1, "floor of " + laid);
                        assertTrue(!laid.outer().isEmpty(), "no outer wall: " + laid);
                        assertTrue(laid.box().height() >= 5, "height of " + laid);
                    }
                    case "samples:mess_hall" -> {
                        assertTrue(area >= 35, "small: " + laid);
                        assertEquals(most, area, "not the largest: " + laid);
                    }
                    case "samples:pantry" -> assertTrue(area <= 15, "large: " + laid);
                    default -> {}
                }
            }
        }
        // Harder rules fail more often, but not so often that there are no such places.
        assertTrue(made > 400, "only " + made + " places of 500");
    }

    @Test
    void whatCantBeLaidOutSaysWhich() {
        // A hall wider than the site.
        Map<String, RoomType> rooms = new LinkedHashMap<>(Samples.rooms());
        rooms.put(
                "samples:mess_hall",
                room(
                        """
                        {"category": "living", "count": {"max": 1},
                         "size": {"width": {"min": 19, "max": 19},
                           "length": {"min": 19, "max": 19}, "height": {"min": 3, "max": 5}}}
                        """));
        Recipe recipe =
                Samples.catalog(Samples.purposes(), rooms).recipe("samples:keep").orElseThrow();
        Place narrow = withFloors(recipe, "slop_poi:surface", 17, 48, range(0, 4), NONE);
        Planner.Result result = Planner.standard().plan(narrow.recipe(), narrow.site(1), 1);
        assertTrue(result.plan().isEmpty());
        assertTrue(
                result.reason().matches("layout: the room of spot \\d+ \\(samples:mess_hall\\).*"),
                result.reason());

        Place low = place("keep", "slop_poi:surface", 23, 7, range(3, 4), NONE);
        result = Planner.standard().plan(low.recipe(), low.site(1), 1);
        assertTrue(result.plan().isEmpty());
        assertTrue(result.reason().contains("height"), result.reason());
    }

    /** The layout step, counted and timed. */
    private static final class Counting implements Step {
        private final LayoutStep step = new LayoutStep();
        final Map<String, AtomicInteger> failures = new ConcurrentHashMap<>();
        final AtomicInteger runs = new AtomicInteger();
        final AtomicLong nanos = new AtomicLong();
        final AtomicLong longest = new AtomicLong();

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
            long start = System.nanoTime();
            Optional<String> failure = step.run(context);
            long took = System.nanoTime() - start;
            nanos.addAndGet(took);
            longest.accumulateAndGet(took, Math::max);
            runs.incrementAndGet();
            failure.ifPresent(why ->
                    failures.computeIfAbsent(
                                    why.replaceAll("spot \\d+( \\(\\S+\\))?", "a spot")
                                            .replaceAll("floor -?\\d+", "a floor"),
                                    key -> new AtomicInteger())
                            .incrementAndGet());
            return failure;
        }
    }

    private static void check(String name, Place place) {
        Counting counting = new Counting();
        Planner planner =
                new Planner(List.of(new ThemeStep(), new MapStep(), new RoomStep(), counting));
        AtomicInteger without = new AtomicInteger();
        LongStream.range(0, LAYOUTS)
                .parallel()
                .forEach(seed -> {
                    Site site = place.site(seed);
                    Planner.Result result = planner.plan(place.recipe(), site, seed);
                    if (result.plan().isEmpty()) {
                        without.incrementAndGet();
                        return;
                    }
                    Plan plan = result.plan().get();
                    try {
                        LayoutCheck.sound(place.recipe(), site, plan);
                    } catch (AssertionError e) {
                        throw new AssertionError(
                                name
                                        + " seed "
                                        + seed
                                        + ": "
                                        + e.getMessage()
                                        + "\n"
                                        + MapText.draw(plan.map())
                                        + LayoutText.draw(plan));
                    }
                });
        TreeMap<String, Integer> failures = new TreeMap<>();
        counting.failures.forEach((why, count) -> failures.put(why, count.get()));
        int failed = failures.values().stream().mapToInt(Integer::intValue).sum();
        System.out.printf(
                "%s: %d layouts, %d without a plan; %d of %d attempts failed (%.1f %%), %.0f us"
                        + " each, at most %.1f ms; %s%n",
                name,
                LAYOUTS,
                without.get(),
                failed,
                counting.runs.get(),
                100.0 * failed / counting.runs.get(),
                counting.nanos.get() / 1000.0 / counting.runs.get(),
                counting.longest.get() / 1e6,
                failures);
        assertTrue(without.get() < LAYOUTS / 100, without.get() + " places without a plan");
        String pictures = System.getProperty("slop.poi.pictures");
        if (pictures != null) {
            for (long seed = 1; seed <= 6; seed++) {
                Planner.Result result = planner.plan(place.recipe(), place.site(seed), seed);
                if (result.plan().isPresent()) {
                    Plan plan = result.plan().get();
                    LayoutPictures.write(
                            Path.of(pictures, name + "-" + seed + ".png"),
                            name
                                    + ", seed "
                                    + seed
                                    + ", "
                                    + plan.rooms().size()
                                    + " rooms, way in "
                                    + place.site(seed).entrance().name().toLowerCase(),
                            plan);
                    System.out.println(name + " seed " + seed + "\n" + LayoutText.draw(plan));
                }
            }
        }
    }
}
