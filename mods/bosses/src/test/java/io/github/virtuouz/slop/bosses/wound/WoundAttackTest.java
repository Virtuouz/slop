package io.github.virtuouz.slop.bosses.wound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WoundAttackTest {
    /** As a player moves in the air, tick by tick. */
    private static double rises(double speed) {
        double high = 0;
        while (speed > 0) {
            high += speed;
            speed = (speed - 0.08) * 0.98;
        }
        return high;
    }

    @Test
    void theySeeHowHighTheyFlyInTheFile() {
        for (double blocks : new double[] {2, 4, 7, 10}) {
            double high = rises(WoundAttack.upward(blocks));
            assertTrue(high <= blocks && high > blocks - 1.2, blocks + ": " + high);
        }
    }

    @Test
    void theMoreItIsHurtTheFasterItGoes() {
        WoundAttack.Blow blow = new WoundAttack.Blow("night", false, 1, 1, 0, 7, 10, 3);
        assertEquals(1, blow.pace(0));
        assertEquals(2, blow.pace(5));
        assertEquals(3, blow.pace(40));
        assertEquals(1, new WoundAttack.Blow("night", false, 1, 1, 0).pace(9));
    }
}
