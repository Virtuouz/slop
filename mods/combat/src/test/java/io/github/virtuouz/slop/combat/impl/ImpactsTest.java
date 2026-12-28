package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.net.ImpactMessage.Reaction;
import org.junit.jupiter.api.Test;

class ImpactsTest {
    @Test
    void noForceMeansNoMotionAndOppositeCutsReactDifferently() {
        assertEquals(Reaction.NONE, Impacts.reaction(0, 1));
        assertEquals(Reaction.FLINCH, Impacts.reaction(.2, 1));
        assertEquals(Reaction.STAGGER, Impacts.reaction(.5, 0));
        assertEquals(Reaction.LIFT, Impacts.reaction(.8, -.7));
        assertEquals(Reaction.DUCK, Impacts.reaction(.8, .7));
        assertEquals(Reaction.THROW, Impacts.reaction(.8, 0));
    }

    @Test
    void withoutTheHopAPushIsStrongerOnRoughGroundThanOnIce() {
        double stone = Impacts.slide(0.6);
        double ice = Impacts.slide(0.98);
        assertTrue(stone > 2 && stone < 2.5, "Stone " + stone);
        assertTrue(ice >= 1 && ice < 1.3, "Ice " + ice);
        assertTrue(Impacts.slide(1) >= 1);
    }
}
