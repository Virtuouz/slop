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
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What the Ninth Tollhouse has outside: a bar over the path and no bare cellar ceilings. */
class TollhouseTest {
    private static Recipe recipe;

    @BeforeAll
    static void load() throws IOException {
        recipe = FamilyPacks.recipe("ninth_tollhouse");
    }

    @Test
    void theBarStandsOverAFreePath() {
        for (long seed = 0; seed < 40; seed++) {
            SavedPlace place = place(seed);
            var blocks = BlockPictures.draw(place).blocks;
            long bar =
                    blocks.values().stream()
                            .filter(s -> s.is(Blocks.MANGROVE_PLANKS) || s.is(Blocks.BIRCH_PLANKS))
                            .count();
            assertEquals(12, bar, "bar of seed " + seed);
            for (BlockPos pos : OutsideBuilder.walked(place)) {
                BlockState state = blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
                assertFalse(
                        state.is(Blocks.MANGROVE_PLANKS) || state.is(Blocks.BIRCH_PLANKS),
                        "the bar is in the way at " + pos + " of seed " + seed);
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
