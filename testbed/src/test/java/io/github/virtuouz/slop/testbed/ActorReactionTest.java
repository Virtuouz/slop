package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.testbed.ActorReaction.Kind;
import org.junit.jupiter.api.Test;

class ActorReactionTest {
    @Test
    void impactThresholdsAndMirroredMotion() {
        var right = new ActorReaction();
        var left = new ActorReaction();
        right.hit(0, 2, 1, 0, 0, false);
        left.hit(0, 2, -1, 0, 0, false);
        assertEquals(Kind.FLINCH, right.sample(2).kind());
        assertTrue(right.sample(2).offset().x > 0);
        assertEquals(-left.sample(2).offset().x, right.sample(2).offset().x);
        assertEquals(-left.sample(2).pose()[4], right.sample(2).pose()[4]);
        assertEquals(left.sample(2).pose()[7], right.sample(2).pose()[10]);
        right.hit(8, 3, 0, 1, 0, false);
        assertEquals(Kind.STAGGER, right.sample(9).kind());
        right.hit(12, 6, 0, 1, 0, false);
        assertEquals(Kind.SLIDE, right.sample(13).kind());
        assertTrue(right.sample(28).offset().z < -2.7);
    }

    @Test
    void proneIgnoresLightHitsAndOnlySurvivorsRise() {
        var victim = new ActorReaction();
        victim.hit(0, 9, 0, 1, 0, false);
        victim.hit(15, 3, 1, 0, 0, false);
        assertEquals(Kind.DOWN, victim.sample(16).kind());
        assertTrue(victim.sample(16).pose()[3] < -80);
        assertEquals(0, victim.sample(36).pose()[3], 1e-6);
        victim.hit(37, 1, 0, 1, 0, true);
        victim.hit(50, 10, 0, 1, 1, false);
        assertEquals(Kind.TERMINAL, victim.sample(100).kind());
        assertTrue(victim.sample(100).pose()[3] < -80);
    }

    @Test
    void airHitCarriesMomentumAndExtendsFlight() {
        var victim = new ActorReaction();
        victim.hit(0, 6, 0, 1, .62, false);
        var apex = victim.sample(8);
        assertEquals(Kind.LAUNCH, apex.kind());
        assertEquals(2.4, apex.offset().y, 1e-6);
        victim.hit(8, 1, -1, 0, .33, false);
        assertEquals(apex.offset(), victim.sample(8).offset());
        assertEquals(Kind.JUGGLE, victim.sample(16).kind());
        assertTrue(victim.sample(16).offset().y > 0);
        assertTrue(victim.sample(9).offset().z < apex.offset().z);
        assertTrue(victim.sample(9).offset().y > apex.offset().y);
        assertEquals(Kind.LAND, victim.sample(24).kind());
        assertEquals(0, victim.sample(24).offset().y);
    }
}
