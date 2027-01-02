package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StaggerPoolTest {
    @Test
    void throwsCrossEdgesByDefault() {
        assertTrue(StaggerSettings.DEFAULT.knockdown().flight().playersThrownOverEdges());
        var defaults =
                KnockdownSettings.CODEC
                        .parse(
                                com.mojang.serialization.JsonOps.INSTANCE,
                                new com.google.gson.JsonObject())
                        .getOrThrow();
        assertTrue(defaults.flight().playersThrownOverEdges());
    }

    @Test
    void ordinaryDrainAndProtection() {
        var s = StaggerSettings.DEFAULT.knockdown();
        StaggerPool bar = new StaggerPool();
        assertFalse(bar.add(0, 16, s.mobBar()));
        for (int tick = 1; tick <= 40; tick++)
            bar.tick(tick, s.drainPerSecond() / 20.0, s.drainDelay(), 0);
        assertEquals(16, bar.points());
        bar.tick(41, s.drainPerSecond() / 20.0, s.drainDelay(), 0);
        assertEquals(15, bar.points());
        assertTrue(bar.add(41, 24, s.mobBar()));
        bar.protect(71, s.mobProtection());
        assertFalse(bar.add(130, 100, s.mobBar()));
        assertEquals(0, bar.points());
        assertTrue(bar.add(131, 30, s.mobBar()));
        bar.protect(140, s.playerProtection());
        assertFalse(bar.add(299, 60, s.playerBar()));
        assertTrue(bar.add(300, 60, s.playerBar()));
    }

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

    @Test
    void throwTable() {
        var s = KnockdownSettings.DEFAULT;
        for (double[] row :
                new double[][] {
                    {25, 10, 1.25},
                    {20, 20, 2},
                    {0, 40, 2},
                    {25, 40, 5.75},
                    {0, 30, .5},
                    {0, 100, 6}
                }) {
            var pool = new StaggerPool();
            pool.add(0, row[0], 30);
            double extra = pool.fill(1, row[1], 30);
            assertEquals(row[0] + row[1] - 30, extra);
            assertEquals(row[2], s.distance(extra), .0001);
            assertEquals(-1, pool.fill(2, 40, 30));
        }
        assertEquals(8, s.duration(1.5));
        assertEquals(16, s.duration(6));
    }
}
