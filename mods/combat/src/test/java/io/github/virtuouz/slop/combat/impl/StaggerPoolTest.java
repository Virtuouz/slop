package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StaggerPoolTest {
    // 3 a second after 8 s, a full bar held for 60 s.
    private static void run(StaggerPool pool, long from, long to) {
        for (long now = from; now <= to; now++) {
            pool.tick(now, 0.15, 160, 1200);
        }
    }

    @Test
    void fillsOnce() {
        StaggerPool pool = new StaggerPool();
        assertFalse(pool.add(0, 90, 100));
        assertTrue(pool.add(1, 15, 100));
        assertEquals(100, pool.points());
        assertFalse(pool.add(2, 15, 100));
        pool.empty();
        assertEquals(0, pool.points());
        assertTrue(pool.add(3, 100, 100));
    }

    @Test
    void takesNothingWithoutSizeOrGain() {
        StaggerPool pool = new StaggerPool();
        assertFalse(pool.add(0, 15, 0));
        assertFalse(pool.add(0, Double.NaN, 100));
        assertFalse(pool.add(0, -5, 100));
        assertEquals(0, pool.points());
    }

    @Test
    void fallsAfterAWhileWithoutAGain() {
        StaggerPool pool = new StaggerPool();
        pool.add(0, 30, 100);
        run(pool, 1, 160);
        assertEquals(30, pool.points());
        run(pool, 161, 180);
        assertEquals(27, pool.points(), 0.001);
        pool.add(180, 15, 100);
        run(pool, 181, 340);
        assertEquals(42, pool.points(), 0.001);
        run(pool, 341, 1000);
        assertEquals(0, pool.points());
    }

    @Test
    void aFullBarWaitsAndIsThenEmptied() {
        StaggerPool pool = new StaggerPool();
        pool.add(0, 100, 100);
        run(pool, 1, 1199);
        assertTrue(pool.full());
        assertEquals(100, pool.points());
        run(pool, 1200, 1200);
        assertFalse(pool.full());
        assertEquals(0, pool.points());
    }

    @Test
    void aGroupMakesTheBarLarger() {
        StaggerSettings settings = StaggerSettings.DEFAULT;
        assertEquals(100, settings.size(100, 0));
        assertEquals(100, settings.size(100, 1));
        assertEquals(150, settings.size(100, 2));
        assertEquals(300, settings.size(100, 5));
        assertEquals(300, settings.size(100, 12));
        assertEquals(750, settings.size(250, 5));
    }
}
