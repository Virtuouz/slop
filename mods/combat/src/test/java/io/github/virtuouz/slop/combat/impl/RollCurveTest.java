package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RollCurveTest {
    @Test
    void theStepsMakeTheWholeDistanceAndGetShorter() {
        double sum = 0;
        double last = Double.MAX_VALUE;
        for (int tick = 0; tick < 12; tick++) {
            double step = RollCurve.step(tick, 12, 3.5);
            assertTrue(step > 0 && step < last, "tick " + tick);
            last = step;
            sum += step;
        }
        assertEquals(3.5, sum, 1.0E-9);
        assertEquals(0, RollCurve.step(12, 12, 3.5));
        assertEquals(2, RollCurve.step(0, 1, 2), 1.0E-9);
    }

    @Test
    void theDefaultRollIsNeverSlowerThanASprint() {
        // A sprinting player covers 5.6 blocks a second.
        for (int tick = 0; tick < 8; tick++) {
            assertTrue(RollCurve.step(tick, 8, 3.5) > 5.6 / 20, "tick " + tick);
        }
        assertEquals(1, RollCurve.covered(1), 1.0E-9);
    }

    @Test
    void sixTicksAreProtectedAndTheSeventhIsNot() {
        for (int elapsed = 0; elapsed <= 6; elapsed++) {
            assertTrue(RollCurve.protects(elapsed, 6), "tick " + elapsed);
        }
        assertFalse(RollCurve.protects(7, 6));
        assertFalse(RollCurve.protects(0, 0));
    }
}
