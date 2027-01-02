package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The two places that go deep below the ground: one of caves, one of ninety rooms. */
class DungeonTest {
    private static Plan plan(Recipe recipe, long seed) {
        return Planner.standard()
                .plan(recipe, FamilyPacks.site(recipe, seed), seed)
                .plan()
                .orElseThrow(() -> new AssertionError("no plan for seed " + seed));
    }

    private static List<Marker> trials(Plan plan) {
        return plan.markers().stream()
                .filter(m -> m.kind() == Marker.Kind.LOOT && m.id().startsWith(Trial.SPAWNER))
                .toList();
    }

    private static boolean inside(Box box, int x, int y, int z) {
        return x >= box.from().x()
                && x < box.from().x() + box.width()
                && y >= box.from().y()
                && y < box.from().y() + box.height()
                && z >= box.from().z()
                && z < box.from().z() + box.length();
    }

    /** What every dungeon has: a walkable plan, a ladder out through nothing but rock. */
    private static void common(Plan plan) {
        assertEquals(List.of(), Walkthrough.walk(plan).problems());
        List<Opening> out =
                plan.openings().stream().filter(o -> o.kind().equals(Opening.WAY_OUT)).toList();
        assertEquals(1, out.size());
        Box ladder = out.get(0).box();
        List<Room> through =
                plan.rooms().stream()
                        .filter(room -> {
                            for (int y = ladder.from().y();
                                    y < ladder.from().y() + ladder.height();
                                    y++) {
                                if (inside(room.box(), ladder.from().x(), y, ladder.from().z())) {
                                    return true;
                                }
                            }
                            return false;
                        })
                        .toList();
        assertEquals(1, through.size(), "the ladder leads through another room");
        for (Marker marker : plan.markers()) {
            assertFalse(
                    marker.pos().x() == ladder.from().x()
                            && marker.pos().z() == ladder.from().z()
                            && marker.pos().y() >= ladder.from().y(),
                    "something stands in the ladder");
        }
        for (Room room : plan.rooms()) {
            room.open().ifPresent(open -> assertTrue(room.box().width() >= 7));
        }
    }

    @Test
    void theCavesAreRoundAndHaveTheirNests() throws IOException {
        Recipe recipe = FamilyPacks.recipe("weavers_prospect");
        for (long seed = 0; seed < 40; seed++) {
            Plan plan = plan(recipe, seed);
            common(plan);
            assertTrue(trials(plan).size() >= 3, "two dens and the pit");
            long cut = plan.rooms().stream().filter(room -> room.open().isPresent()).count();
            assertTrue(cut * 2 >= plan.rooms().size(), "most of it is caves");
        }
    }

    @Test
    void aVeryLargeDungeonHasHallsAndBossesOnManyFloors() throws IOException {
        Recipe recipe = FamilyPacks.recipe("choir_below");
        for (long seed = 0; seed < 8; seed++) {
            Plan plan = plan(recipe, seed);
            common(plan);
            assertTrue(plan.rooms().size() >= 72);
            Set<Integer> floors = new HashSet<>();
            plan.rooms().forEach(room -> floors.add(room.floor()));
            assertEquals(5, floors.size());
            assertTrue(
                    plan.rooms().stream().filter(room -> room.box().height() >= 9).count() >= 10);
            assertTrue(trials(plan).size() >= 9);
        }
    }

    @Test
    void theSameSeedGivesTheSameDungeon() throws IOException {
        Recipe recipe = FamilyPacks.recipe("weavers_prospect");
        assertEquals(plan(recipe, 7), plan(recipe, 7));
    }
}
