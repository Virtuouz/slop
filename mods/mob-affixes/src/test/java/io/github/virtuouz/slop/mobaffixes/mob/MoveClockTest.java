package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MoveClockTest {
    private static final int BLEND = 2;

    // The blend starts with the first frame and takes BLEND of the animation's ticks; only then is
    // the clock asked. The strike must still be seen on the server's tick, neither late nor early.
    @Test
    void theStrikeIsSeenOnTheServersTick() {
        for (double windUp : new double[] {6, 12, 20, 30, 44}) {
            for (double speed : new double[] {0.5, 1, 1.6}) {
                for (double first : new double[] {0, 0.7, 2.5}) {
                    double strike = windUp * speed;
                    MoveClock clock = new MoveClock();
                    boolean blended = MoveClock.blends(first, speed, strike, BLEND);
                    clock.start(strike, blended);
                    double last = 0;
                    double passed = first + (blended ? BLEND / speed : 0);
                    for (; passed < windUp; passed += 0.25) {
                        double time = clock.at(passed * speed);
                        assertTrue(time >= last && time < strike, "early " + windUp + " " + speed);
                        // Soft: it hurries, and doesn't jump.
                        assertTrue(!blended || time - last <= speed * 1.5 + 1e-9 || windUp < 12);
                        last = time;
                    }
                    assertEquals(strike, clock.at(windUp * speed), 1e-9, windUp + " " + speed);
                }
            }
        }
    }

    @Test
    void aMoveSeenLateIsJumpedInto() {
        assertFalse(MoveClock.blends(15, 1, 20, BLEND));
        // Nor is there a blend when the strike is all but here.
        assertFalse(MoveClock.blends(0, 1, 2, BLEND));
        MoveClock clock = new MoveClock();
        clock.start(20, false);
        assertEquals(15, clock.at(15), 1e-9);
    }

    @Test
    void itNeverGoesBack() {
        MoveClock clock = new MoveClock();
        clock.start(20, false);
        clock.at(10);
        assertEquals(10, clock.at(8), 1e-9);
    }

    @Test
    void aWarningStretchesTheWholeMove() {
        MoveClock.Timing timing = MoveClock.timing(10, 20, 40, false);
        assertEquals(5, timing.due(), 1e-9);
        assertEquals(20, MoveClock.timing(40, 20, 40, false).due(), 1e-9);
        assertEquals(25, MoveClock.timing(50, 20, 40, false).due(), 1e-9);
    }

    @Test
    void aRecoveryOfItsOwnKeepsItsSpeed() {
        for (int warning : new int[] {10, 20, 40}) {
            for (int passed = 0; passed <= warning; passed++) {
                assertEquals(
                        MoveClock.timing(passed, 20, warning, false).due(),
                        MoveClock.timing(passed, 20, warning, true).due(),
                        1e-9,
                        "the warning is as before");
            }
            MoveClock.Timing later = MoveClock.timing(warning + 7, 20, warning, true);
            assertEquals(27, later.due(), 1e-9);
            assertEquals(1, later.speed(), 1e-9);
        }
    }
}
