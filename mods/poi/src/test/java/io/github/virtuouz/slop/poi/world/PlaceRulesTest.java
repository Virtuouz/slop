package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.HistoryTest;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlaceRulesTest {
    private static final int N = 10_000;

    @BeforeAll
    static void load() throws IOException {
        HistoryTest.load();
    }

    @Test
    void aQuarterOfStartsInAnyOrder() {
        PlaceRules rules = new PlaceRules(0.25, Map.of(), Map.of(), Optional.empty());
        PlaceRules none = new PlaceRules(0, Map.of(), Map.of(), Optional.empty());
        List<ChunkPos> chunks =
                IntStream.range(0, N).mapToObj(i -> new ChunkPos(i - 5000, 35)).toList();
        List<ChunkPos> kept = chunks.stream().filter(c -> rules.keeps(385, c)).toList();
        System.out.printf("Starts kept: %d of %d%n", kept.size(), N);
        assertEquals(N * 0.25, kept.size(), 5 * Math.sqrt(N * 0.25 * 0.75));
        assertEquals(
                kept.reversed(),
                chunks.reversed().parallelStream().filter(c -> rules.keeps(385, c)).toList());
        assertTrue(chunks.stream().noneMatch(c -> none.keeps(385, c)));
        assertTrue(chunks.stream().allMatch(c -> PlaceRules.NONE.keeps(385, c)));
    }

    @Test
    void kindsMultiplyRarityAndDoNotChangeOldDraws() {
        Recipe house = HistoryTest.house("review:whole");
        Recipe keep = other(house, "a:keep", 2);
        PlaceRules rules =
                new PlaceRules(
                        1,
                        Map.of(house.id(), 1.0, keep.id(), 6.0, "a:crypt", 0.0),
                        Map.of(),
                        Optional.empty());
        assertFalse(rules.allows(other(house, "a:crypt", 1)));
        assertFalse(rules.allows(other(house, "a:tower", 1)));
        RandomSource random = RandomSource.create(385);
        RandomSource old = RandomSource.create(184);
        RandomSource neutral = RandomSource.create(184);
        int keeps = 0;
        for (int i = 0; i < N; i++) {
            List<Recipe> both = List.of(house, keep);
            if (rules.draw(new ArrayList<>(both), random) == keep) {
                keeps++;
            }
            Recipe expected = old.nextDouble() * 1.5 < 1 ? house : keep;
            assertEquals(expected, PlaceRules.NONE.draw(new ArrayList<>(both), neutral));
            assertEquals(old.nextLong(), neutral.nextLong());
        }
        System.out.printf("Keeps chosen: %d of %d%n", keeps, N);
        assertEquals(N * 0.75, keeps, 5 * Math.sqrt(N * 0.75 * 0.25));
    }

    private static Recipe other(Recipe base, String id, int rarity) {
        Poi poi = base.poi();
        return new Recipe(
                id,
                new Poi(
                        poi.purpose(),
                        poi.styles(),
                        poi.histories(),
                        poi.site(),
                        poi.size(),
                        rarity,
                        poi.floors()),
                base.purpose(),
                base.shape(),
                base.rooms(),
                base.roomTags(),
                base.styles(),
                base.histories());
    }
}
