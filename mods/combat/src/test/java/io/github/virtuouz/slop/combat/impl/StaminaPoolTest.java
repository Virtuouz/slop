package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The plan's values: 100, back at 1 a tick, 20 ticks after the last use. */
class StaminaPoolTest {
    private final StaminaPool pool = new StaminaPool();

    private boolean spend(long now, double cost) {
        return pool.spend(now, cost, 100, 1, 20);
    }

    private double get(long now) {
        return pool.get(now, 100, 1, 20);
    }

    @Test
    void comesBackASecondAfterTheLastUse() {
        assertEquals(100, get(0));
        assertTrue(spend(0, 60));
        assertEquals(40, get(20));
        assertEquals(50, get(30));
        assertTrue(spend(30, 10));
        assertEquals(40, get(50));
        assertEquals(100, get(1000));
    }

    @Test
    void neverGoesBelowZero() {
        assertTrue(spend(5, 90));
        assertFalse(spend(5, 11));
        assertEquals(10, get(5));
        assertTrue(spend(5, 10));
        assertEquals(0, get(5));
        assertFalse(spend(6, 1));
    }

    @Test
    void aRefusedUseDoesNotDelayTheReturn() {
        assertTrue(spend(0, 100));
        assertFalse(spend(25, 20));
        assertEquals(20, get(40));
    }

    @Test
    void aLoweredMaximumCounts() {
        assertTrue(spend(0, 10));
        assertEquals(50, pool.get(0, 50, 1, 20));
    }
}
