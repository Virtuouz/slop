package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class DrawnMotionTest {
    @Test
    void brakingLungeDoesNotRunPastTheStop() {
        var step = new Vec3(1.2, 0, 1.7);
        var reverse = new Vec3(-.2, 0, -.3);
        var corner = DrawnMotion.travelArc(Vec3.ZERO, step, reverse, 1);
        double dt = 1e-5;
        var a = DrawnMotion.travelArc(Vec3.ZERO, step, reverse, 1 - dt);
        var b = DrawnMotion.travelArc(reverse, reverse, Vec3.ZERO, dt);
        assertEquals(
                0, corner.distanceTo(DrawnMotion.travelArc(reverse, reverse, Vec3.ZERO, 0)), 1e-10);
        assertEquals(0, corner.subtract(a).scale(1 / dt).distanceTo(reverse), 2e-5);
        assertEquals(0, b.subtract(corner).scale(1 / dt).distanceTo(reverse), 2e-5);
        for (int i = 0; i <= 16; i++) {
            var p = DrawnMotion.travelArc(Vec3.ZERO, step, reverse, i / 16.0);
            assertTrue(p.x <= 0 && p.z <= 0);
        }
    }

    @Test
    void airborneTurnKeepsVelocityAndAccelerationAtTheKnot() {
        var a = new Vec3(0, 0, 0);
        var b = new Vec3(1.2, 0, 1.1);
        var c = new Vec3(1.6, 0, 3.1);
        var d = new Vec3(1.3, 0, 3.5);
        var e = new Vec3(.9, 0, 3.6);
        double h = .0001;
        var knot = DrawnMotion.flightArc(a, b, c, d, 1);
        assertEquals(0, knot.distanceTo(DrawnMotion.flightArc(b, c, d, e, 0)), 1e-10);
        var left = knot.subtract(DrawnMotion.flightArc(a, b, c, d, 1 - h)).scale(1 / h);
        var right = DrawnMotion.flightArc(b, c, d, e, h).subtract(knot).scale(1 / h);
        assertEquals(0, left.distanceTo(right), 2e-4);
        var acceleration = right.subtract(left).scale(1 / h);
        assertEquals(0, acceleration.distanceTo(d.add(b).subtract(c.scale(2))), 2e-4);
    }

    @Test
    void acceleratedPickupMeetsTheClipAtItsOwnSpeed() {
        assertEquals(0, DrawnMotion.lead(0));
        assertEquals(0, DrawnMotion.lead(.00001) / .00001, .00002);
        double last = -1;
        for (int i = 0; i <= 64; i++) {
            double t = i / 16.0;
            double tick = t + DrawnMotion.lead(4 - t);
            assertTrue(tick > last && tick <= 4);
            last = tick;
        }
    }

    @Test
    void distinguishPackedStridesFromCurvedTravel() {
        var end = new Vector3f(1, 1, 2);
        assertTrue(DrawnMotion.straight(new Vector3f(), new Vector3f(.501f, .6f, 1), end));
        org.junit.jupiter.api.Assertions.assertFalse(
                DrawnMotion.straight(new Vector3f(), new Vector3f(.5f, .6f, .97f), end));
    }
}
