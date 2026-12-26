package io.github.virtuouz.slop.biomes.review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.virtuouz.slop.biomes.review.Search.Point;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SearchTest {
    @Test
    void findsTheNearestOfAllPoints() {
        Random random = new Random(380);
        for (int round = 0; round < 40; round++) {
            int x = random.nextInt(2000) - 1000;
            int z = random.nextInt(2000) - 1000;
            int within = 1000 + random.nextInt(4000);
            // A few spots, each a square of 100 blocks.
            int[][] spots = new int[3][];
            for (int i = 0; i < spots.length; i++) {
                spots[i] = new int[] {random.nextInt(8000) - 4000, random.nextInt(8000) - 4000};
            }
            Search.Is is =
                    (atX, atZ) -> {
                        for (int[] spot : spots) {
                            if (Math.abs(atX - spot[0]) < 50 && Math.abs(atZ - spot[1]) < 50) {
                                return true;
                            }
                        }
                        return false;
                    };
            Point found = Search.nearest(is, x, z, within, 32, () -> true);
            double nearest = Double.MAX_VALUE;
            for (int column = -200; column <= 200; column++) {
                for (int row = -200; row <= 200; row++) {
                    Point point = new Point(x + column * 32, z + row * 32);
                    double away = point.distance(x, z);
                    if (away <= within && is.at(point.x(), point.z())) {
                        nearest = Math.min(nearest, away);
                    }
                }
            }
            if (nearest == Double.MAX_VALUE) {
                assertNull(found);
            } else {
                assertEquals(nearest, found.distance(x, z), 1e-9, "round " + round);
            }
        }
    }

    /** A corner of an inner ring is farther than the side of a much outer one. */
    @Test
    void looksPastACorner() {
        Search.Is is = (x, z) -> x == 15 * 32 && z == 15 * 32 || x == 18 * 32 && z == 0;
        assertEquals(new Point(18 * 32, 0), Search.nearest(is, 0, 0, 2000, 32, () -> true));
    }

    @Test
    void stopsWhenToldTo() {
        assertNull(Search.nearest((x, z) -> true, 0, 0, 2000, 32, () -> false));
    }
}
