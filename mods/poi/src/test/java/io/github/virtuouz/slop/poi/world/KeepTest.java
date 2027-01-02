package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.FamilyPacks;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What must be in a room is there, or there is no plan. */
class KeepTest {
    private static final String HOUSE = "slop_places:ninth_tollhouse/";
    private static final String CLUE = HOUSE + "delivery_mark";

    /** The clue alone, without the chest that history spares anyway. */
    private static Recipe with(Piece piece) throws IOException {
        Recipe of = FamilyPacks.recipe("ninth_tollhouse");
        Map<String, Piece> pieces = new HashMap<>(of.pieces());
        pieces.put(CLUE, piece);
        return new Recipe(
                of.id(),
                of.poi(),
                of.purpose(),
                of.shape(),
                of.rooms(),
                of.roomTags(),
                of.styles(),
                of.histories(),
                pieces);
    }

    @Test
    void aClueOutlastsHistory() throws IOException {
        Recipe usual = FamilyPacks.recipe("ninth_tollhouse");
        Piece bench = usual.pieces().get(HOUSE + "held_goods");
        Recipe recipe =
                with(
                        new Piece(
                                bench.at(),
                                new IntRange(1, 1),
                                false,
                                true,
                                bench.variants(),
                                List.of()));
        int left = 0;
        for (long seed = 0; seed < 300; seed++) {
            var plan =
                    Planner.standard()
                            .plan(recipe, FamilyPacks.site(recipe, seed), seed)
                            .plan()
                            .orElseThrow();
            left += plan.damage().isPresent() ? 1 : 0;
            assertTrue(
                    plan.markers().stream().anyMatch(m -> m.id().startsWith("minecraft:hay_block")),
                    "no clue in seed " + seed);
        }
        assertTrue(left > 50, "only " + left + " left by their people");
    }

    @Test
    void withoutItThereIsNoPlan() throws IOException {
        Piece clue = FamilyPacks.recipe("ninth_tollhouse").pieces().get(CLUE);
        Recipe recipe =
                with(
                        new Piece(
                                clue.at(),
                                new IntRange(0, 0),
                                false,
                                true,
                                clue.variants(),
                                List.of()));
        List<String> reasons = new ArrayList<>();
        for (long seed = 0; seed < 10; seed++) {
            var result = Planner.standard().plan(recipe, FamilyPacks.site(recipe, seed), seed);
            assertTrue(result.plan().isEmpty());
            reasons.add(result.reason());
        }
        // The last of a plan's attempts may have ended before the furniture.
        String why = "furnish: " + HOUSE + "confiscated has no room for " + CLUE;
        assertTrue(reasons.contains(why), reasons.toString());
    }
}
