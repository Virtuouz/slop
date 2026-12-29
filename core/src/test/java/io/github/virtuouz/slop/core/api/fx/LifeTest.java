package io.github.virtuouz.slop.core.api.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LifeTest {
    private static final float NEVER = Float.NaN;

    @Test
    void comesStaysAndGoesByItself() {
        Life life = new Life(10, 20, 5);
        assertEquals(0, life.level(0, NEVER));
        assertEquals(0.5F, life.level(5, NEVER));
        assertEquals(1, life.level(10, NEVER));
        assertEquals(1, life.level(30, NEVER));
        assertEquals(0.6F, life.level(32, NEVER), 1e-6);
        assertEquals(0, life.level(35, NEVER));
        assertFalse(life.over(34.9F, NEVER));
        assertTrue(life.over(35, NEVER));
        assertEquals(1, life.left(10));
        assertEquals(0.5F, life.left(20));
        assertEquals(0, life.left(99));
    }

    @Test
    void staysUntilItIsEnded() {
        Life life = new Life(10, -1, 5);
        assertEquals(1, life.level(100000, NEVER));
        assertFalse(life.over(100000, NEVER));
        assertEquals(1, life.left(100000));
        assertEquals(0.5F, life.level(102.5F, 100));
        assertEquals(0.5F, life.going(102.5F, 100));
        assertTrue(life.over(105, 100));
    }

    @Test
    void endedWhileItCameItGoesFromWhereItHadGotTo() {
        Life life = new Life(10, -1, 10);
        assertEquals(0.4F, life.level(4, 4), 1e-6);
        assertEquals(0.2F, life.level(9, 4), 1e-6);
        assertTrue(life.over(14, 4));
    }

    @Test
    void anEndAfterItsOwnChangesNothing() {
        Life life = new Life(0, 20, 10);
        assertEquals(life.level(25, NEVER), life.level(25, 24));
        assertEquals(0.5F, life.level(25, 24));
    }

    @Test
    void withoutTimesItIsThereAtOnceAndGoneAtOnce() {
        Life life = new Life(0, -1, 0);
        assertEquals(1, life.level(0, NEVER));
        assertEquals(1, life.level(7, 7));
        assertEquals(0, life.level(7.01F, 7));
        assertTrue(life.over(7, 7));
    }
}
