package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class PlannerTest {
    /** A step that only draws a number, to see what each one gets. */
    private record Draw(String name, List<Long> seen, boolean steady, int failures)
            implements Step {
        @Override
        public Set<Key<?>> inputs() {
            return Set.of();
        }

        @Override
        public Set<Key<?>> outputs() {
            return Set.of();
        }

        @Override
        public Optional<String> run(StepContext context) {
            seen.add((steady ? context.steadyRandom() : context.random()).nextLong());
            return seen.size() <= failures ? Optional.of("not yet") : Optional.empty();
        }
    }

    private static long draw(Function<Draw, Planner> planner) {
        Draw draw = new Draw("draw", new ArrayList<>(), false, 0);
        planner.apply(draw).plan(Examples.recipe(), Examples.SITE, 7);
        return draw.seen().get(0);
    }

    @Test
    void aStepsNumbersDontDependOnTheOtherSteps() {
        long alone = draw(step -> Planner.standard().after(ThemeStep.NAME, step));
        Draw more = new Draw("more", new ArrayList<>(), false, 0);
        long after =
                draw(step -> Planner.standard().after(ThemeStep.NAME, step).after("theme", more));
        assertEquals(alone, after);
        assertTrue(more.seen().get(0) != alone, "Two steps drew the same");
    }

    @Test
    void aFailedStepIsTriedAgainWithNewNumbers() {
        Draw changing = new Draw("changing", new ArrayList<>(), false, 2);
        Draw steady = new Draw("steady", new ArrayList<>(), true, 0);
        Planner planner =
                Planner.standard().after(ThemeStep.NAME, steady).after("steady", changing);
        assertTrue(planner.plan(Examples.recipe(), Examples.SITE, 3).plan().isPresent());
        assertEquals(3, Set.copyOf(changing.seen()).size());
        assertEquals(1, Set.copyOf(steady.seen()).size());

        Draw never = new Draw("never", new ArrayList<>(), false, Integer.MAX_VALUE);
        Planner.Result result =
                Planner.standard()
                        .after(ThemeStep.NAME, never)
                        .plan(Examples.recipe(), Examples.SITE, 3);
        assertTrue(result.plan().isEmpty());
        assertEquals("never: not yet", result.reason());
    }

    /** Small sites, where most of the maps that can be drawn have too many rooms. */
    @Test
    void aSiteThatCanHaveAPlanGetsOne() {
        Recipe cellar =
                Review.only(
                        Examples.recipe("cellar"), Examples.id("stone"), Examples.id("abandoned"));
        Site site = Review.site(cellar, 242084, 220);
        Planner.Result found = Planner.standard().plan(cellar, site, 242084);
        assertEquals("", found.reason());
        LayoutCheck.sound(cellar, site, found.plan().orElseThrow());

        for (String place : List.of("cellar", "crypt", "nether_hall", "watchtower")) {
            Recipe recipe = Examples.recipe(place);
            List<Long> without =
                    LongStream.range(0, 5000)
                            .parallel()
                            .filter(seed ->
                                    Planner.standard()
                                            .plan(recipe, Review.site(recipe, seed, 220), seed)
                                            .plan()
                                            .isEmpty())
                            .boxed()
                            .toList();
            assertEquals(List.of(), without, place);
        }
    }

    @Test
    void anUnfitSiteGivesAReason() {
        Site small = new Site("slop_poi:surface", 3, 3, 40, Facing.NORTH, List.of());
        Planner.Result result = Planner.standard().plan(Examples.recipe(), small, 1);
        assertTrue(result.plan().isEmpty());
        assertEquals("theme: the site is too small", result.reason());
    }

    @Test
    void aStepNeedsWhatItReadsToBeMadeBefore() {
        Step reader =
                new Step() {
                    @Override
                    public String name() {
                        return "reader";
                    }

                    @Override
                    public Set<Key<?>> inputs() {
                        return Set.of(Key.ROOM_MAP);
                    }

                    @Override
                    public Set<Key<?>> outputs() {
                        return Set.of();
                    }

                    @Override
                    public Optional<String> run(StepContext context) {
                        return Optional.empty();
                    }
                };
        assertThrows(
                IllegalArgumentException.class,
                () -> Planner.standard().after(ThemeStep.NAME, reader));
    }

    @Test
    void theSameSeedGivesTheSamePlanAlsoInParallel() {
        Recipe recipe = Examples.recipe();
        Planner planner = Planner.standard();
        List<Planner.Result> one =
                LongStream.range(0, 1000)
                        .mapToObj(seed -> planner.plan(recipe, Examples.SITE, seed))
                        .toList();
        List<Planner.Result> many =
                LongStream.range(0, 1000)
                        .parallel()
                        .mapToObj(seed -> planner.plan(Examples.recipe(), Examples.SITE, seed))
                        .toList();
        assertEquals(one, many);
    }

    @Test
    void plansSurviveSavingAndLoading() {
        Box box = new Box(new Pos(1, -2, 3), 4, 5, 6);
        Plan plan =
                new Plan(
                        Examples.id("watchtower"),
                        new Theme(Examples.id("stone"), Examples.id("abandoned")),
                        Long.MIN_VALUE,
                        new RoomMap(
                                List.of(
                                        new RoomMap.Spot(0, Optional.of(Examples.id("lookout"))),
                                        new RoomMap.Spot(1, Optional.empty())),
                                List.of(
                                        new RoomMap.Connection(
                                                0, 1, RoomMap.Mark.LOCKED, Optional.of(0))),
                                List.of(0, 1)),
                        List.of(new Volume("tower", box)),
                        List.of(new Room(0, box, -1, List.of(Facing.NORTH))),
                        List.of(
                                new Door(
                                        0, 1, RoomMap.Mark.LOCKED, box, List.of(box), Facing.EAST)),
                        List.of(new Stairs(1, 0, RoomMap.Mark.SECRET, "spiral", box, Facing.WEST)),
                        List.of(new Opening("window", box, Facing.NORTH)),
                        List.of(
                                new Marker(
                                        Marker.Kind.BOSS,
                                        "other:boss",
                                        new Pos(0, 0, 0),
                                        Facing.SOUTH,
                                        1)));
        var saved = Plan.CODEC.encodeStart(JsonOps.INSTANCE, plan).getOrThrow();
        assertEquals(Plan.VERSION, saved.getAsJsonObject().get("version").getAsInt());
        assertEquals(plan, Examples.read(Plan.CODEC, saved));

        JsonObject newer = saved.getAsJsonObject().deepCopy();
        newer.addProperty("version", Plan.VERSION + 1);
        var error = Plan.CODEC.parse(JsonOps.INSTANCE, newer).error().orElseThrow();
        assertTrue(error.message().contains("plan version " + (Plan.VERSION + 1)), error.message());
    }
}
