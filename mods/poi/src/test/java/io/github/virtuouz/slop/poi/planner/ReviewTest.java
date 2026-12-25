package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the review tools say and draw. */
class ReviewTest {
    private static String all(List<String> lines) {
        return String.join("\n", lines);
    }

    private static Plan plan(Recipe recipe) {
        for (long seed = 0; seed < 50; seed++) {
            var result =
                    Planner.standard()
                            .plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed);
            if (result.plan().isPresent()) {
                return result.plan().get();
            }
        }
        throw new AssertionError("No plan for " + recipe.id());
    }

    @Test
    void aSeedDecidesTheSiteAndItsSide() {
        Recipe recipe = Samples.recipe("keep");
        assertEquals(Review.site(recipe, 41, 99), Review.site(recipe, 41, 99));
        for (long seed = -5; seed < 5; seed++) {
            for (var side : io.github.virtuouz.slop.poi.planner.plan.Facing.values()) {
                assertEquals(side, Review.facing(Review.facing(seed, side)));
            }
        }
    }

    @Test
    void aNamedThemeIsTheOnlyOneToChoose() {
        Recipe recipe = Examples.recipe();
        Recipe narrowed = Review.only(recipe, Examples.id("stone"), Examples.id("abandoned"));
        assertEquals(1, narrowed.poi().styles().size());
        assertEquals(Examples.id("abandoned"), narrowed.poi().histories().get(0).id());
    }

    @Test
    void everyRoomIsExplainedInPlainWords() {
        for (String name : Samples.names()) {
            Recipe recipe = Samples.recipe(name);
            Plan plan = plan(recipe);
            String told = all(Explain.plan(recipe, plan));
            for (RoomMap.Spot spot : plan.map().spots()) {
                assertTrue(told.contains("Spot " + spot.id() + " is " + spot.room().get()), told);
            }
            assertTrue(told.contains("Why it is in the place: "), told);
            assertTrue(told.contains("Rules that keep "), told);
            // No rule is left in the files' notation.
            assertFalse(told.contains("{") || told.contains("\""), told);
        }
        // The entrance's own rule, for the other spots.
        Recipe keep = Samples.recipe("keep");
        Plan plan = plan(keep);
        String entrance = all(Explain.room(keep, plan, plan.map().entrance()));
        assertTrue(entrance.contains("an entrance room only stands at the entrance"), entrance);
    }

    @Test
    void aPlanWithoutItsFilesStillTellsWhatItRecords() {
        Plan plan = plan(Samples.recipe("keep"));
        String told = all(Explain.room(null, plan, plan.map().entrance()));
        assertTrue(told.contains("rooms from the entrance"), told);
        assertTrue(told.contains("data packs have changed"), told);
    }

    @Test
    void aPositionIsFoundInItsRoom() {
        Plan plan = plan(Samples.recipe("palace"));
        for (var room : plan.rooms()) {
            assertEquals(room.spot(), Explain.at(plan, room.box().from()).get().spot().get());
        }
        assertTrue(
                Explain.at(plan, new io.github.virtuouz.slop.poi.planner.plan.Pos(-99, 0, 0))
                        .isEmpty());
    }

    @Test
    void aFailedPlanSaysWhatEachAttemptRanInto() {
        // A throne room that can't be: a dead end with three doors.
        Map<String, RoomType> rooms = new TreeMap<>(Samples.rooms());
        rooms.put(
                "samples:throne_room",
                Examples.read(
                        RoomType.CODEC,
                        com.google.gson.JsonParser.parseString(
                                "{\"category\": \"ceremonial\", \"requires\":"
                                        + " [{\"zone\": [\"core\"], \"dead_end\": true},"
                                        + " {\"doors\": {\"min\": 3}}]}")));
        Catalog catalog = Samples.catalog(Samples.purposes(), rooms);
        List<String> reasons = new ArrayList<>();
        RoomMap[] map = {RoomMap.EMPTY};
        String needing =
                catalog.recipes().values().stream()
                        .filter(r ->
                                r.purpose().rooms().required().stream()
                                        .anyMatch(n -> n.id().equals("samples:throne_room")))
                        .findFirst()
                        .orElseThrow()
                        .id();
        Recipe recipe = catalog.recipe(needing).orElseThrow();
        var result =
                Planner.standard()
                        .plan(
                                recipe,
                                Review.site(recipe, 3, Integer.MAX_VALUE),
                                3,
                                (why, reached) -> {
                                    reasons.add(why);
                                    map[0] = reached;
                                });
        assertTrue(result.plan().isEmpty());
        assertEquals(Planner.ATTEMPTS, reasons.size());
        assertEquals(result.reason(), reasons.get(Planner.ATTEMPTS - 1));
        String told = all(Explain.failure(recipe, reasons, map[0]));
        assertTrue(told.contains("of " + Planner.ATTEMPTS + " attempts: rooms: "), told);
        assertTrue(told.contains("samples:throne_room: "), told);
        assertTrue(told.contains("in the core zone"), told);
    }

    @Test
    void checkNamesRoomsThatNeverAppearAndRecipesThatFail() {
        Map<String, RoomType> rooms = new TreeMap<>(Samples.rooms());
        // Fits nowhere, but no rule of it shows that when the files are read.
        rooms.put(
                "samples:nook",
                Examples.read(
                        RoomType.CODEC,
                        com.google.gson.JsonParser.parseString(
                                "{\"category\": \"storage\", \"requires\":"
                                        + " [{\"rooms_from_entrance\": {\"min\": 100}}]}")));
        Map<String, Purpose> purposes = new TreeMap<>(Samples.purposes());
        var keep = purposes.get("samples:keep");
        var optional = new ArrayList<>(keep.rooms().optional());
        optional.add(new io.github.virtuouz.slop.poi.planner.data.Weighted("samples:nook", 1));
        purposes.put(
                "samples:keep",
                new Purpose(
                        new Purpose.Rooms(keep.rooms().required(), optional, keep.rooms().rare()),
                        keep.shape(),
                        keep.roomCount(),
                        keep.routeLength(),
                        keep.branches(),
                        keep.loops(),
                        keep.rules()));
        Catalog catalog = Samples.catalog(purposes, rooms);
        String told =
                all(
                        Checker.check(
                                Planner.standard(), catalog, catalog.problems(), 40, () -> false));
        assertTrue(told.contains("samples:keep: samples:nook never appeared in "), told);
        assertFalse(told.contains("samples:keep often fails"), told);

        String failing = all(Checker.check(Examples.ROOMS, catalog, List.of(), 1, () -> true));
        assertTrue(failing.contains("Stopped before the end."), failing);
        // A planner that never gets past the rooms.
        Planner broken =
                Planner.standard()
                        .replace(
                                RoomStep.NAME,
                                new Step() {
                                    @Override
                                    public String name() {
                                        return RoomStep.NAME;
                                    }

                                    @Override
                                    public java.util.Set<Key<?>> inputs() {
                                        return java.util.Set.of();
                                    }

                                    @Override
                                    public java.util.Set<Key<?>> outputs() {
                                        return java.util.Set.of(Key.ROOM_MAP);
                                    }

                                    @Override
                                    public java.util.Optional<String> run(StepContext context) {
                                        return java.util.Optional.of("never");
                                    }
                                });
        String often = all(Checker.check(broken, catalog, List.of(), 5, () -> false));
        assertTrue(often.contains("samples:keep often fails: no plan for 5 of 5 seeds"), often);
        assertTrue(often.contains("rooms: never"), often);
        assertFalse(often.contains("never appeared"), often);
    }

    @Test
    void picturesAreDrawnWithoutTheGame(@TempDir Path folder) throws IOException {
        PictureTool.write(folder, Samples.recipe("crypt"), 2);
        try (var files = Files.list(folder)) {
            List<Path> pictures = files.toList();
            assertEquals(4, pictures.size(), pictures.toString());
            for (Path picture : pictures) {
                assertTrue(ImageIO.read(picture.toFile()).getWidth() >= 600, picture.toString());
            }
        }
    }
}
