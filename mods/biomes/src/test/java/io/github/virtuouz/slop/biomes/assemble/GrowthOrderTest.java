package io.github.virtuouz.slop.biomes.assemble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class GrowthOrderTest {
    private static GrowthOrder<String> order(List<List<List<String>>> biomes) {
        return new GrowthOrder<>(biomes, Function.identity());
    }

    @Test
    void othersDecideAndTheRestComesLast() {
        GrowthOrder<String> order =
                order(List.of(List.of(List.of("z", "m")), List.of(List.of("m", "b"))));
        assertEquals(
                List.of("z", "m", "b", "a", "x"),
                order.sort(0, List.of("x", "b", "a", "m", "z", "m")));
        assertEquals(List.of("a", "z"), order.sort(7, List.of("z", "a")), "a step nobody uses");
    }

    @Test
    void eachStepHasItsOwnOrder() {
        GrowthOrder<String> order = order(List.of(List.of(List.of("b", "a"), List.of("a", "b"))));
        assertEquals(List.of("b", "a"), order.sort(0, List.of("a", "b")));
        assertEquals(List.of("a", "b"), order.sort(1, List.of("b", "a")));
    }

    @Test
    void whereOthersContradictEachOtherTheFirstCounts() {
        GrowthOrder<String> order =
                order(
                        List.of(
                                List.of(List.of("b", "a", "c")),
                                List.of(List.of("c", "b")),
                                List.of(List.of("c", "d"))));
        assertEquals(List.of("b", "a", "c", "d"), order.sort(0, List.of("a", "b", "c", "d")));
        assertEquals(Set.of(new GrowthOrder.Conflict<>("c", "b")), order.conflicts());
        assertTrue(order(List.of()).conflicts().isEmpty());
    }
}
