package io.github.virtuouz.slop.biomes.review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.biomes.review.Search.Point;
import org.junit.jupiter.api.Test;

class SpotsTest {
    @Test
    void findsTheMiddleAndTheBorder() {
        // A wide land with a narrow arm, in which the start is.
        Search.Is is =
                (x, z) ->
                        x >= 0 && x <= 320 && z >= 0 && z <= 320
                                || x > 320 && x <= 640 && z >= 0 && z <= 32;
        Spots.Land land = Spots.of(is, new Point(624, 16));
        assertEquals(new Point(160, 160), land.middle());
        Point edge = land.edge();
        assertTrue(is.at(edge.x(), edge.z()));
        assertEquals(160, edge.distance(160, 160));
    }

    @Test
    void landWithoutAnEndHasNoBorder() {
        Spots.Land land = Spots.of((x, z) -> true, new Point(100, -100));
        assertEquals(new Point(100, -100), land.middle());
        assertNull(land.edge());
    }
}
