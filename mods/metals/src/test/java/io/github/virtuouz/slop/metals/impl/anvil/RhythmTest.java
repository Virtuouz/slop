package io.github.virtuouz.slop.metals.impl.anvil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RhythmTest {
    @Test
    void theBeatGoesOnForWhoeverWaits() {
        for (int beat = 1; beat <= 5; beat++) {
            int at = beat * Rhythm.BEAT;
            assertTrue(Rhythm.onBeat(at));
            assertTrue(Rhythm.onBeat(at - Rhythm.WINDOW) && Rhythm.onBeat(at + Rhythm.WINDOW));
            assertFalse(Rhythm.onBeat(at - Rhythm.WINDOW - 1));
            assertFalse(Rhythm.onBeat(at + Rhythm.WINDOW + 1));
        }
    }

    @Test
    void nothingIsOnTheBeatRightAfterABlow() {
        for (int since = 0; since < Rhythm.BEAT - Rhythm.WINDOW; since++) {
            assertFalse(Rhythm.onBeat(since), "After " + since);
        }
    }

    @Test
    void theGlowIsStrongestOnTheBeat() {
        assertEquals(0, Rhythm.near(0));
        assertEquals(0, Rhythm.near(Rhythm.BEAT / 2.0), 1.0E-9);
        assertEquals(1, Rhythm.near(Rhythm.BEAT), 1.0E-9);
        assertEquals(1, Rhythm.near(3 * Rhythm.BEAT), 1.0E-9);
    }

    @Test
    void aSlowConnectionIsNoDisadvantageAndNoTrick() {
        assertEquals(0, Rhythm.late(0, true));
        assertEquals(4, Rhythm.late(200, true));
        // The own hammer falls before the server knows of it, so the next beat comes earlier.
        assertEquals(1, Rhythm.late(200, false));
        assertEquals(0, Rhythm.late(50, false));
        assertEquals(Rhythm.BEAT, Rhythm.late(1_000_000, true));
    }
}
