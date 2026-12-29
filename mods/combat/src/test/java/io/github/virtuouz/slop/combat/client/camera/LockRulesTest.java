package io.github.virtuouz.slop.combat.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LockRulesTest {
    private static final LockRules NEAR = new LockRules(3, .8, 4);
    private static final LockRules CENTRE = new LockRules(5, .99, 100);
    private static final LockRules FAR = new LockRules(7, .99, 121);

    @Test
    void aimFitsTheBodyAtBothEndsOfTheScale() {
        assertEquals(1.24, LockRules.aimHeight(2, 1.62, 6), 1e-6);
        assertEquals(2.82, LockRules.aimHeight(40, 1.62, 2), 1e-6);
        assertEquals(19.62, LockRules.aimHeight(40, 1.62, 30), 1e-6);
        assertEquals(.4, LockRules.aimHeight(20, -12, 14), 1e-6);
    }

    @Test
    void aimBeforeDistanceThenId() {
        assertEquals(
                CENTRE,
                LockRules.choose(List.of(FAR, NEAR, new LockRules(8, .99, 100), CENTRE), null));
        assertNull(
                LockRules.choose(
                        List.of(new LockRules(1, .7, 1), new LockRules(2, 1, 1025)), null));
        assertTrue(new LockRules(1, 1, 1024).inView());
    }

    @Test
    void cycleWrapsAndNeverPicksTheSameEnemy() {
        List<LockRules> group = List.of(FAR, NEAR, CENTRE);
        assertEquals(FAR, LockRules.choose(group, 5));
        assertEquals(NEAR, LockRules.choose(group, 7));
        assertNull(LockRules.choose(List.of(NEAR), 3));
    }

    @Test
    void onlyRecentMouseDisplacementReleases() {
        Flick flick = new Flick();
        for (int i = 0; i < 1000; i++) {
            assertTrue(flick.turn(i * 10, .2, 0) < LockRules.RELEASE_DEGREES);
        }
        assertEquals(10, flick.turn(11000, -10, 0), 1e-8);
        assertEquals(0, flick.turn(11100, 10, 0), 1e-8);
        assertEquals(15, flick.turn(12000, 15, 0), 1e-8);
        assertEquals(25, flick.turn(12500, 0, 20), 1e-8);
        assertEquals(20, flick.turn(12501, 0, 0), 1e-8);
    }

    @Test
    void graceOnlyForLostSight() {
        assertTrue(LockRules.keep(true, 1600, 5, 24.99));
        assertFalse(LockRules.keep(true, 0, 6, 0));
        assertFalse(LockRules.keep(true, 1601, 0, 0));
        assertFalse(LockRules.keep(false, 0, 0, 0));
        assertFalse(LockRules.keep(true, 0, 0, 25));
    }

    @Test
    void followsTheShortArcWithTheSameEaseAcrossFrames() {
        assertEquals(9, LockRules.turn(90, 1));
        assertEquals(-4.5, LockRules.turn(-90, .5));
        double half = LockRules.turn(-358, .5);
        assertTrue(half > 0 && half < 2);
        assertEquals(LockRules.turn(2, 1), half + LockRules.turn(2 - half, .5), 1e-9);
    }
}
