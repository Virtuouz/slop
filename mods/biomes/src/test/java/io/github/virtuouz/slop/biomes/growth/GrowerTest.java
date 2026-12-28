package io.github.virtuouz.slop.biomes.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;

class GrowerTest {
    @Test
    void stoppingEarlyKeepsTheSamePlantsAtEveryEdge() {
        for (int sides = 0; sides < 16; sides++) {
            int mask = sides;
            IntPredicate same = side -> (mask & (1 << side)) != 0;
            double limit = (1 + Integer.bitCount(mask)) / 5.0;
            for (int i = 0; i < 100; i++) {
                double roll = i / 100.0;
                assertEquals(roll < limit, Grower.enoughSides(roll, same));
            }
        }
        assertTrue(
                Grower.enoughSides(
                        0.39,
                        side -> {
                            assertEquals(0, side);
                            return true;
                        }));
    }
}
