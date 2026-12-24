package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaceTest {
    @Test
    void playsAtTheShareOfTheSpeedItWasMadeFor() {
        assertEquals(1, new Pace().rate(4, 4, 0), 1e-9);
        assertEquals(1.5, new Pace().rate(6, 4, 0), 1e-9);
    }

    @Test
    void staysWithinItsLimits() {
        assertEquals(Pace.SLOWEST, new Pace().rate(0.1, 4, 0), 1e-9);
        assertEquals(Pace.FASTEST, new Pace().rate(40, 4, 0), 1e-9);
    }

    @Test
    void followsAChangeOfSpeedSmoothly() {
        Pace pace = new Pace();
        pace.rate(4, 4, 0);
        double first = pace.rate(6, 4, 1);
        assertTrue(first > 1 && first < 1.2, "jumped to " + first);
        double last = first;
        for (int tick = 2; tick < 60; tick++) {
            last = pace.rate(6, 4, tick);
        }
        assertEquals(1.5, last, 0.01);
    }

    @Test
    void doesNotRaceItsLegsAfterATeleport() {
        Pace pace = new Pace();
        pace.rate(4, 4, 0);
        // An enderman that is gone eight blocks within three ticks.
        for (int tick = 1; tick <= 3; tick++) {
            assertEquals(1, pace.rate(53, 4, tick), 1e-9);
        }
        assertEquals(1, pace.rate(4, 4, 4), 1e-9);
    }

    @Test
    void doesNotDependOnTheFrameRate() {
        Pace slow = new Pace();
        Pace fast = new Pace();
        slow.rate(4, 4, 0);
        fast.rate(4, 4, 0);
        double once = slow.rate(6, 4, 1);
        double often = 0;
        for (int frame = 1; frame <= 4; frame++) {
            often = fast.rate(6, 4, frame / 4.0);
        }
        assertEquals(once, often, 1e-9);
    }
}
