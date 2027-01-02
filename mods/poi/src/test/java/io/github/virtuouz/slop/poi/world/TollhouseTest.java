package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.FamilyPacks;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.world.outside.OutsideBuilder;
import java.io.IOException;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What the Ninth Tollhouse has outside: a bar over the path and no bare cellar ceilings. */
class TollhouseTest {
    private static Recipe recipe;

    @BeforeAll
    static void load() throws IOException {
        recipe = FamilyPacks.recipe("ninth_tollhouse");
    }

    /** The bar lies across the road, clear of the house and of the way to its door. */
    @Test
    void theBarLiesAcrossTheRoad() {
        for (long seed = 0; seed < 40; seed++) {
            SavedPlace place = place(seed);
            var blocks = BlockPictures.draw(place).blocks;
            var bar =
                    blocks.entrySet().stream()
                            .filter(e ->
                                    e.getValue().is(Blocks.MANGROVE_PLANKS)
                                            || e.getValue().is(Blocks.BIRCH_PLANKS))
                            .map(java.util.Map.Entry::getKey)
                            .toList();
            assertEquals(6, bar.size(), "bar of seed " + seed);
            for (BlockPos pos : bar) {
                assertTrue(pos.getY() == 2, "it lies at the height of a waist");
                assertFalse(
                        OutsideBuilder.walked(place).contains(pos),
                        "the bar is in the way at " + pos + " of seed " + seed);
                assertTrue(
                        place.plan().volumes().stream()
                                .noneMatch(v -> inside(v.box(), pos.getX(), pos.getZ())),
                        "the bar is in the house");
            }
        }
    }

    @Test
    void cellarsLieUnderSod() {
        int covered = 0;
        for (long seed = 0; seed < 40; seed++) {
            SavedPlace place = place(seed);
            for (var entry : BlockPictures.draw(place).blocks.entrySet()) {
                BlockPos pos = entry.getKey();
                if (pos.getY() != 0 || entry.getValue().isAir()) {
                    continue;
                }
                boolean house =
                        place.plan().volumes().stream()
                                .anyMatch(v -> inside(v.box(), pos.getX(), pos.getZ()));
                assertTrue(
                        house || !entry.getValue().is(Blocks.CALCITE),
                        "a bare ceiling at " + pos + " of seed " + seed);
                covered += !house && entry.getValue().is(Blocks.GRASS_BLOCK) ? 1 : 0;
            }
        }
        assertTrue(covered > 0, "no cellar reached out from under a house");
    }

    private static boolean inside(io.github.virtuouz.slop.poi.planner.plan.Box box, int x, int z) {
        return x >= box.from().x()
                && x < box.from().x() + box.width()
                && z >= box.from().z()
                && z < box.from().z() + box.length();
    }

    private static SavedPlace place(long seed) {
        Site site = FamilyPacks.site(recipe, seed);
        Plan plan = Planner.standard().plan(recipe, site, seed).plan().orElseThrow();
        return BlockPictures.place(recipe, plan, site);
    }
}
