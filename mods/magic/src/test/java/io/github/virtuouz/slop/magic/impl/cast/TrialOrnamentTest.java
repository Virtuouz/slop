package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.impl.cast.TrialOrnament.FIRST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrialOrnamentTest {
    @Test
    void beats() {
        assertEquals(20, FIRST.opening(false, true, false) + 7);
        assertEquals(15, FIRST.opening(false, false, false) + 7);
        assertEquals(20, FIRST.opening(true, false, true));
        assertEquals(60, FIRST.cycle());
        assertTrue(FIRST.blasts().get(0).scale() < FIRST.blasts().get(1).scale());
        assertTrue(FIRST.blasts().get(1).scale() < FIRST.blasts().get(2).scale());
        assertEquals(
                8, FIRST.blasts().stream().mapToDouble(TrialOrnament.Release::power).sum(), .001);
        for (int i = 0; i < 3; i++) {
            int start = 20 * i;
            assertEquals(start + 12, FIRST.release(i));
            assertTrue(FIRST.canCancel(start + 9));
            assertFalse(FIRST.canCancel(start + 10));
            assertFalse(FIRST.canCancel(start + 12));
            assertTrue(FIRST.canCancel(start + 13));
            for (int j = 0; j < 20; j++)
                assertEquals(
                        j >= 12 && j < 12 + FIRST.slide(i) ? 0 : .9,
                        FIRST.speed(start + j) * 4.317,
                        1e-6);
        }
    }

    @Test
    void force() {
        var config = io.github.virtuouz.slop.magic.impl.MagicConfig.Force.DEFAULT;
        assertEquals(.25, config.recoil(0));
        assertEquals(.4, config.recoil(1));
        assertEquals(.9, config.recoil(2));
        assertEquals(2.5, config.beam());
        assertTrue(config.boss() < config.throwDistance(0));
        for (int i = 1; i < 3; i++)
            assertTrue(config.throwDistance(i) > config.throwDistance(i - 1));
        for (int ticks : new int[] {5, 10}) {
            var push = new net.minecraft.world.phys.Vec3(.5, 0, -2);
            var moved = net.minecraft.world.phys.Vec3.ZERO;
            for (int tick = 0; tick < ticks; tick++) {
                var part = Recoil.slice(push, tick, ticks);
                assertTrue(part.dot(push) > 0);
                moved = moved.add(part);
                if (tick + 1 == ticks / 2) assertTrue(moved.length() > .5 * push.length());
            }
            assertEquals(0, moved.distanceTo(push), 1e-9);
        }
    }

    @Test
    void shell() {
        assertEquals(0, FIRST.charges(1, true));
        assertEquals(3, FIRST.charges(0, true));
        assertEquals(1, FIRST.charges(61, false));
        assertEquals(2, FIRST.charges(60, false));
    }

    @Test
    void powers() {
        assertFalse(FIRST.beamActive(11));
        assertTrue(FIRST.beamActive(12));
        assertTrue(FIRST.beamActive(21));
        assertFalse(FIRST.beamActive(22));
        assertFalse(FIRST.pulling(9));
        assertTrue(FIRST.pulling(10));
        assertTrue(FIRST.pulling(89));
        assertFalse(FIRST.pulling(90));
        assertFalse(FIRST.pullPlayer(false, false, true));
        assertTrue(FIRST.pullPlayer(true, false, true));
        assertTrue(FIRST.pullPlayer(false, true, true));
        assertFalse(FIRST.pullPlayer(true, true, false));
    }
}
