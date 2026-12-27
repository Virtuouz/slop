package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.HistoryTest;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.SamePlans;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Worlds that exist must go on as they began: the same seed gives the same place, block for block.
 * The hashes were recorded before places of parts came (#486). If a change to today's places is
 * wanted, record them anew and say so in the changelog.
 */
class SamePlacesTest {
    @BeforeAll
    static void load() throws IOException {
        HistoryTest.load();
    }

    @Test
    void plansStay() {
        Map<String, String> expected =
                Map.of("samples", "e3b7b68c95e5c557", "houses", "7b3d803b9797f53a");
        assertEquals(
                new TreeMap<>(expected),
                new TreeMap<>(Map.of("samples", SamePlans.samples(), "houses", houses())));
    }

    private static String houses() {
        List<String> lines = new ArrayList<>();
        for (String history : HISTORIES) {
            Recipe recipe = HistoryTest.house(history);
            for (int seed = 1; seed <= 25; seed++) {
                lines.add(encoded(HistoryTest.plan(recipe, seed, Damage.Climate.MILD)));
            }
        }
        return SamePlans.hash(lines);
    }

    private static final List<String> HISTORIES =
            List.of("review:whole", "slop_poi:abandoned", "slop_poi:burned", "slop_poi:occupied");

    private static String encoded(Plan plan) {
        return Plan.CODEC.encodeStart(JsonOps.INSTANCE, plan).getOrThrow().toString();
    }

    @Test
    void blocksStay() {
        List<String> lines = new ArrayList<>();
        for (String history : HISTORIES) {
            Recipe recipe = HistoryTest.house(history);
            for (int seed = 1; seed <= 6; seed++) {
                Plan plan = HistoryTest.plan(recipe, seed, Damage.Climate.MILD);
                Map<BlockPos, String> blocks = new TreeMap<>(Comparator.naturalOrder());
                PoiWorld.BUILDER.build(
                        Prepared.of(
                                new SavedPlace(
                                        BlockPos.ZERO,
                                        plan,
                                        recipe.styles().get(plan.theme().style()),
                                        recipe.histories().get(history),
                                        Optional.empty())),
                        new Drawn(blocks));
                blocks.forEach((pos, block) -> lines.add(pos.toShortString() + " " + block));
            }
        }
        assertEquals("de832847a8557f5a", SamePlans.hash(lines));
    }

    private record Drawn(Map<BlockPos, String> blocks) implements Canvas {
        @Override
        public int minX() {
            return -64;
        }

        @Override
        public int maxX() {
            return 63;
        }

        @Override
        public int minZ() {
            return -64;
        }

        @Override
        public int maxZ() {
            return 63;
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            blocks.put(new BlockPos(x, y, z), state.toString());
        }

        @Override
        public void chest(int x, int y, int z, Direction facing, String lootTable) {
            blocks.put(new BlockPos(x, y, z), facing + lootTable);
        }

        @Override
        public void mob(int x, int y, int z, Direction facing, String type) {
            blocks.put(new BlockPos(x, y, z), facing + type);
        }
    }
}
