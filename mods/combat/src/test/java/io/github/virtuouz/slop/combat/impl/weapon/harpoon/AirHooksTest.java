package io.github.virtuouz.slop.combat.impl.weapon.harpoon;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AirHooksTest {
    @Test
    void threeBitesAndNoReplay() {
        var trip = new AirHooks.Trip();
        for (int i = 0; i < 3; i++) {
            trip.latch();
            trip.release(i, 100);
            assertFalse(trip.take(i, 102));
            assertFalse(trip.take(i + 1, 103));
            assertEquals(i < 2, trip.take(i, 103));
            assertFalse(trip.take(i, 108));
        }
        assertTrue(trip.full());
        assertFalse(new AirHooks.Trip().take(2, 109));
    }
}
