package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HaltTest {
    private static double shown(Halt halt, double time) {
        return time - halt.behind(time);
    }

    @Test
    void itStandsAndCatchesUpWithoutGoingBackOrJumping() {
        Halt halt = new Halt();
        halt.bite(10.3, 1);
        assertEquals(10.3, shown(halt, 10.3), 1.0E-9);
        assertEquals(10.3, shown(halt, 10.8), 1.0E-9);
        double last = shown(halt, 10);
        for (double time = 10.01; time < 16; time += 0.01) {
            double now = shown(halt, time);
            assertTrue(now >= last - 1.0E-9, "back at " + time);
            assertTrue(now - last < 0.02, "a jump at " + time);
            assertTrue(now <= time, "ahead at " + time);
            last = now;
        }
        assertEquals(14.3, shown(halt, 14.3), 1.0E-9);
    }

    @Test
    void aSecondVictimOfTheSameBlowAddsNothing() {
        Halt one = new Halt();
        Halt two = new Halt();
        one.bite(5, 1);
        two.bite(5, 1);
        two.bite(5.4, 1);
        for (double time = 5; time < 10; time += 0.1) {
            assertEquals(one.behind(time), two.behind(time), 1.0E-9);
        }
    }

    @Test
    void theLastBlowOfAFlurryHoldsItAgainWithoutAJump() {
        Halt halt = new Halt();
        halt.bite(5, 1);
        // Known a moment ahead, and before the first is caught up.
        assertTrue(halt.behind(6.9) > 0.1);
        halt.bite(7.2, 1);
        double last = shown(halt, 6.9);
        for (double time = 6.91; time < 13; time += 0.01) {
            double now = shown(halt, time);
            assertTrue(now >= last - 1.0E-9, "back at " + time);
            assertTrue(now - last < 0.02, "a jump at " + time);
            last = now;
        }
        assertEquals(shown(halt, 7.2), shown(halt, 7.7), 1.0E-9);
        assertEquals(11.2, shown(halt, 11.2), 1.0E-9);
    }

    @Test
    void ordinaryHitUsesTheOriginalReleaseCurve() {
        Halt halt = new Halt();
        halt.bite(0, 1);
        double expected =
                Halt.STANDS
                        * io.github.virtuouz.slop.combat.impl.pose.Leftover.place(
                                (1 - Halt.STANDS) / (4 - Halt.STANDS));
        assertEquals(expected, halt.behind(1), 1e-9);
    }

    @Test
    void differentHoldsClearBeforeTheNextContactOrLink() {
        Halt halt = new Halt();
        for (double[] beat : new double[][] {{12, .2}, {32, .6}, {62, 1.2}}) {
            double at = beat[0];
            double duration = beat[1];
            assertEquals(at, shown(halt, at));
            halt.hold(at, duration);
            assertEquals(at, shown(halt, at + duration), 1e-9);
            assertTrue(shown(halt, at + duration + .01) > at);
            assertEquals(at + 4, shown(halt, at + 4));
        }
    }

    @Test
    void releaseStartsAtRestAndRejoinsAtRunningSpeed() {
        for (double length : new double[] {.2, .58, 2}) {
            Halt halt = new Halt();
            halt.hold(0, length);
            double dt = .0001;
            assertEquals(0, shown(halt, length + dt) / dt, .001);
            assertEquals(1, (4 - shown(halt, 4 - dt)) / dt, .001);
            for (double t = 0; t < 4; t += .01) {
                assertTrue(shown(halt, t) <= t);
                assertTrue(shown(halt, t + dt) >= shown(halt, t) - 1e-9);
            }
        }
    }

    @Test
    void turnedOffItDoesNothing() {
        Halt halt = new Halt();
        halt.bite(5, 0);
        assertEquals(0, halt.behind(5.3));
    }

    @Test
    void itWaitsForABladeThatIsNotThereYet() {
        Halt halt = new Halt();
        halt.bite(6, 1);
        assertEquals(0, halt.behind(5.5));
        assertEquals(6, shown(halt, 6.5), 1.0E-9);
    }
}
