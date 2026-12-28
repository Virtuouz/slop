package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RecoilTest {
    @Test
    void partsYieldInOrderAndReturnToRestInSevenTicks() {
        for (double delay : new double[] {0, .3, .72, 1}) {
            assertEquals(0, Recoil.pulse(delay, delay));
            assertEquals(1, Recoil.pulse(2 + delay, delay));
            assertEquals(.5F, Recoil.pulse(5.5 + delay, delay));
            assertEquals(0, Recoil.pulse(9 + delay, delay));
        }
        assertTrue(Recoil.pulse(1, 0) > Recoil.pulse(1, .3));
        assertTrue(Recoil.pulse(1, .3) > Recoil.pulse(1, .72));
        assertTrue(Recoil.pulse(1, .72) > Recoil.pulse(1, 1));
    }
}
