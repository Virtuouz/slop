package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import java.nio.file.Path;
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

    /** A kind of place, its counts as large as such a place gets. */
    private record Place(Recipe recipe, String kind, int width, int length, int height) {
        Site site(long seed) {
            return new Site(
                    kind, width, length, height, Facing.values()[(int) (seed % 4)], List.of());
        }
    }

    private static Place place(
            String shape,
            IntRange rooms,
            IntRange route,
            IntRange branches,
            IntRange loops,
            String kind,
            int side,
            int height,
            IntRange up,
            IntRange down) {
        Recipe example = Examples.recipe();
        Purpose purpose =
                new Purpose(
                        new Purpose.Rooms(
                                List.of(new Purpose.Needed(Examples.id("lookout"), 1)),
                                List.of(),
                                List.of()),
                        "slop_poi:" + shape,
                        rooms,
                        route,
                        branches,
                        loops);
        Poi poi =
                new Poi(
                        example.poi().purpose(),
                        example.poi().styles(),
                        example.poi().histories(),
                        kind,
                        new Size(range(7, side), range(7, side), range(5, height)),
                        1,
                        new Floors(up, down));
        Recipe recipe =
                new Recipe(
                        example.id(),
                        poi,
                        purpose,
                        Examples.shape(shape),
                        example.rooms(),
                        example.roomTags(),
                        example.styles(),
                        example.histories());
        return new Place(recipe, kind, side, side, height);
    }

    private static final IntRange NONE = range(0, 0);

    private static Place tower() {
        return place(
                "line",
                range(4, 9),
                range(3, 7),
                range(0, 2),
                range(0, 1),
                "slop_poi:surface",
                19,
                48,
                range(2, 6),
                NONE);
    }

    private static Place crypt() {
        return place(
                "net",
                range(10, 24),
                range(5, 9),
                range(2, 6),
                range(1, 3),
                "slop_poi:underground",
                48,
                32,
                NONE,
                range(1, 3));
    }

    private static Place outpost() {
        return place(
                "hub",
                range(7, 16),
                range(3, 5),
                range(2, 6),
                range(0, 2),
                "slop_poi:surface",
                48,
                24,
                NONE,
                NONE);
    }

    private static Place keep() {
        return place(
                "hub",
                range(8, 14),
                range(4, 5),
                range(2, 5),
                range(0, 1),
                "slop_poi:surface",
                33,
                40,
                range(1, 3),
                range(1, 2));
    }

    @Test
    void upwardsIsAlwaysSound() {
        check("up", tower());
    }

    @Test
    void downwardsIsAlwaysSound() {
        check("down", crypt());
    }

    @Test
    void flatIsAlwaysSound() {
        check("flat", outpost());
    }

    @Test
    void aTowerWithACellarIsAlwaysSound() {
        check("mixed", keep());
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
        Planner planner = new Planner(List.of(new ThemeStep(), new MapStep(), counting));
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
                                name + " seed " + seed + ": " + e.getMessage() + "\n"
                                        + MapText.draw(plan.map()) + LayoutText.draw(plan));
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
                            name + ", seed " + seed + ", " + plan.rooms().size() + " rooms, way in "
                                    + place.site(seed).entrance().name().toLowerCase(),
                            plan);
                    System.out.println(name + " seed " + seed + "\n" + LayoutText.draw(plan));
                }
            }
        }
    }
}
