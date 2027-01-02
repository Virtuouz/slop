package io.github.virtuouz.slop.combat.impl.move.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HammerLaneTest {
    @Test
    void neverStacksWithKnockback() {
        for (double gap : new double[] {.6, 1.2, 1.7}) {
            for (double velocity : new double[] {-.15, 0, .1, .3}) {
                double push = HammerLane.guide(gap, velocity);
                assertTrue(push >= 0);
                assertEquals(0, HammerLane.guide(gap, velocity + push), 1e-9);
                if (push > 0) assertTrue(velocity + push <= HammerLane.RIM - gap);
            }
        }
    }

    @Test
    void easesOffBeforeTheRim() {
        assertTrue(HammerLane.guide(.7, 0) > HammerLane.guide(1.6, 0));
        assertEquals(0, HammerLane.guide(HammerLane.RIM, 0));
        assertEquals(0, HammerLane.guide(1.2, .35));
    }
}
