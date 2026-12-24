package io.github.virtuouz.slop.bosses.hole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HolePhaseTest {
    private final HoleLook look = HoleLook.DEFAULT;

    @Test
    void opensLightFirstThenSphereThenDisk() {
        HolePhase early = HolePhase.at(look, look.openTicks() * 0.35F, -1);
        assertTrue(early.point() > 0.5F);
        assertEquals(0, early.sphere());
        HolePhase later = HolePhase.at(look, look.openTicks() * 0.6F, -1);
        assertTrue(later.sphere() > later.disk());
        HolePhase open = HolePhase.at(look, look.openTicks(), -1);
        assertEquals(1, open.sphere());
        assertEquals(1, open.disk());
        assertEquals(0, open.point());
        assertEquals(0, open.flare());
    }

    @Test
    void collapsesIntoAGlowThatFades() {
        HolePhase end = HolePhase.at(look, 1000, look.closeTicks());
        assertEquals(0, end.sphere());
        assertEquals(1, end.flare(), 0.001);
        HolePhase over = HolePhase.at(look, 1000, look.closeTicks() + HoleLook.GLOW_TICKS);
        assertEquals(0, over.flare());
    }

    @Test
    void nothingJumps() {
        for (int closing : new int[] {-1, 0}) {
            HolePhase before = null;
            for (float t = 0; t < 120; t += 1) {
                HolePhase now =
                        closing < 0 ? HolePhase.at(look, t, -1) : HolePhase.at(look, 1000 + t, t);
                if (before != null) {
                    assertTrue(Math.abs(now.sphere() - before.sphere()) < 0.15F, "sphere " + t);
                    assertTrue(Math.abs(now.glow() - before.glow()) < 0.25F, "glow " + t);
                    assertTrue(Math.abs(now.flare() - before.flare()) < 0.25F, "flare " + t);
                }
                before = now;
            }
        }
    }
}
