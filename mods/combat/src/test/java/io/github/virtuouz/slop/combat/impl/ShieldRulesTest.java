package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.data.ShieldMove;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShieldRulesTest {
    @Test
    void accelerateWithoutChangingDistance() {
        assertEquals(26, ShieldRules.ramTicks(.8));
        assertEquals(30, ShieldRules.ramTicks(.7));
        for (double speed : new double[] {.6, .7, .8, 1}) {
            int duration = ShieldRules.ramTicks(speed);
            double sum = 0, last = 0;
            for (int n = 1; n <= duration; n++) {
                double step = ShieldRush.distance(n, duration);
                assertTrue(step > last);
                sum += step;
                last = step;
            }
            assertEquals(7, sum, 1e-10);
        }
    }

    @Test
    void plantedFeetRejectImpulseButStillTouchTheFloor() {
        assertEquals(new Vec3(0, -.01, 0), ShieldRules.plant(new Vec3(1, .3, 1)));
        assertEquals(new Vec3(0, -.08, 0), ShieldRules.plant(new Vec3(-1, -.08, 1)));
    }

    @Test
    void wallFace() {
        var face = new Vec3(0, 0, 1);
        assertTrue(
                ShieldCover.contact(new Vec3(1.49, 2.49, 1), face.scale(-2), face, 3, 2.5) != null);
        assertTrue(
                ShieldCover.contact(new Vec3(1.51, 2.49, 1), face.scale(-2), face, 3, 2.5) == null);
    }

    @Test
    void limitedTurn() {
        assertEquals(3F, ShieldRush.steer(0, 90));
        assertEquals(181F, ShieldRush.steer(179, -179));
    }

    @Test
    void shieldCone() {
        var face = new Vec3(0, 0, 1);
        assertTrue(ShieldCover.behind(new Vec3(0, 0, -3), face));
        assertFalse(ShieldCover.behind(new Vec3(2, 0, -1), face));
        assertFalse(ShieldCover.behind(new Vec3(0, 0, -3.1), face));
        assertTrue(ShieldCover.contact(face, face.scale(-2), face, 1.6, 2) != null);
        assertTrue(ShieldCover.contact(face, face, face, 1.6, 2) == null);
    }

    @Test
    void playedContacts() {
        assertEquals(1, KnightClock.rate(.8));
        assertEquals(9, KnightClock.delay("Bash", 0));
        assertEquals(9, KnightClock.delay("Advance", 0));
        assertEquals(17, KnightClock.delay("Advance", 1));
        assertEquals(24, KnightClock.delay("Advance", 2));
        assertEquals(20, KnightClock.delay("Set-and-Trip", 0));
        assertEquals(18, KnightClock.delay("Counter-Forward", 0));
        assertEquals(15, KnightClock.delay("Charge", 0));
        assertEquals(85, KnightClock.delay("Stand-Behind-Me", 5));
    }

    @Test
    void counterExpires() {
        assertFalse(ShieldCounter.within(-1));
        assertTrue(ShieldCounter.within(0));
        assertTrue(ShieldCounter.within(14));
        assertTrue(ShieldCounter.within(18));
        assertFalse(ShieldCounter.within(19));
    }

    @Test
    void shieldChoices() {
        assertEquals("bash", ShieldMove.name(StepWay.NONE));
        assertEquals("advance", ShieldMove.name(StepWay.FORWARD));
        assertEquals("rim", ShieldMove.name(StepWay.RIGHT));
        assertEquals("rim", ShieldMove.name(StepWay.LEFT));
        assertEquals("", ShieldMove.name(StepWay.BACK));
    }

    @Test
    void defaultThrowsForward() {
        assertEquals(2, Deflection.travel(StepWay.NONE, 90, Vec3.ZERO).length(), .001);
        assertEquals(
                Deflection.travel(StepWay.FORWARD, 90, Vec3.ZERO),
                Deflection.travel(StepWay.NONE, 90, Vec3.ZERO));
    }

    @Test
    void walking() {
        assertEquals(.6F, ShieldRules.pace(1, 0));
        assertEquals(.45F, ShieldRules.pace(-1, 0));
        assertEquals(.45F, ShieldRules.pace(0, 1));
        assertEquals(.45F, ShieldRules.pace(1, -1));
    }

    @Test
    void noRefreshAndRollingBashLimit() {
        var window = new ShieldRules.Opening();
        assertTrue(window.start(0, true));
        assertFalse(window.start(29, false));
        assertTrue(window.start(30, false));
        assertFalse(window.start(79, true));
        assertFalse(window.start(80, true));
        assertTrue(window.start(160, true));
    }
}
