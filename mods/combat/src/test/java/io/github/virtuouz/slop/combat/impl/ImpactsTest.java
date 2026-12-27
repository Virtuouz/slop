package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.combat.impl.net.ImpactMessage.Reaction;
import org.junit.jupiter.api.Test;

class ImpactsTest {
    @Test
    void noForceMeansNoMotionAndOppositeCutsReactDifferently() {
        assertEquals(Reaction.NONE, Impacts.reaction(0, 1));
        assertEquals(Reaction.FLINCH, Impacts.reaction(.2, 1));
        assertEquals(Reaction.STAGGER, Impacts.reaction(.5, 0));
        assertEquals(Reaction.LIFT, Impacts.reaction(.8, -.7));
        assertEquals(Reaction.FALL, Impacts.reaction(.8, .7));
        assertEquals(Reaction.THROW, Impacts.reaction(.8, 0));
    }
}
