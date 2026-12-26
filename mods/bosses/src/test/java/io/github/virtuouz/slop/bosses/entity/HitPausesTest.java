package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class HitPausesTest {
    private static final UUID ONE = new UUID(0, 1);
    private static final UUID TWO = new UUID(0, 2);

    private final HitPauses pauses = new HitPauses();

    private void turn(UUID attacker, int now, int left, float hurt, int expected, float before) {
        assertEquals(
                new HitPauses.Pause(expected, before), pauses.turnTo(attacker, now, left, hurt));
    }

    @Test
    void theSameAttackerKeepsTheirPause() {
        turn(ONE, 100, 0, 0, 0, 0);
        turn(ONE, 103, 17, 8, 17, 8);
    }

    @Test
    void eachAttackerHasTheirOwn() {
        turn(ONE, 100, 0, 0, 0, 0);
        // One has struck for 8, which began 20 ticks.
        turn(TWO, 100, 20, 8, 0, 0);
        turn(ONE, 104, 16, 5, 16, 8);
        turn(TWO, 106, 14, 8, 14, 5);
    }

    @Test
    void whatNobodyDealtHasOneTogether() {
        turn(ONE, 100, 0, 0, 0, 0);
        turn(null, 100, 20, 8, 0, 0);
        // Fire burnt for 1. It isn't in the way of a blow, nor a blow in the way of it.
        turn(ONE, 102, 18, 1, 18, 8);
        turn(null, 104, 16, 8, 16, 1);
    }

    @Test
    void theyAreForgottenWhenTheyAreOver() {
        for (int i = 0; i < 500; i++) {
            pauses.turnTo(new UUID(1, i), 100 + 30 * i, i == 0 ? 0 : 1, 5);
            assertEquals(i == 0 ? 0 : 1, pauses.size());
        }
        pauses.clear();
        assertEquals(0, pauses.size());
    }
}
