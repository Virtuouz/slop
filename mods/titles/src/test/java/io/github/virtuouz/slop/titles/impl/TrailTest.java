package io.github.virtuouz.slop.titles.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrailTest {
    private final Trail trail = new Trail();

    @Test
    void staysAMomentAndThenFollows() {
        assertEquals(1, trail.update(1, 0));
        assertEquals(1, trail.update(0.5, 10));
        assertEquals(1, trail.update(0.5, 20));
        double later = trail.update(0.5, 40);
        assertTrue(later < 1 && later > 0.5);
        assertEquals(0.5, trail.update(0.5, 200));
    }

    @Test
    void healingAndANewLifeLeaveNone() {
        trail.update(1, 0);
        trail.update(0.1, 10);
        assertEquals(1, trail.update(1, 12));
    }

    @Test
    void aBarFirstSeenHalfEmptyHasNone() {
        assertEquals(0.4, trail.update(0.4, 500));
    }
}
