package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DetailDistanceTest {
    private static boolean far(boolean wasFar, double distance) {
        return DetailDistance.far(wasFar, distance * distance, 16);
    }

    @Test
    void keepsWhatItSaidNearTheEdge() {
        assertFalse(far(false, 16.9));
        assertTrue(far(true, 15.1));
    }

    @Test
    void changesWellPastTheEdge() {
        assertTrue(far(false, 17.1));
        assertFalse(far(true, 14.9));
    }
}
