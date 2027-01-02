package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FootworkTest {
    @Test
    void supportCancelsTravelAndSwingClearsTheFloor() {
        for (var heading : new Vec3[] {new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(-1, 0, 0)}) {
            var points = new Vec3[11];
            points[7] = new Vec3(-.15, .55, 0);
            Footwork.solve(points, 7, new Vec3(-.15, 0, 0), 0);
            var foot = points[10];
            Footwork.solve(points, 7, foot.subtract(heading.scale(.132)), 0);
            assertEquals(0, points[10].add(heading.scale(.132)).distanceTo(foot), 1e-6);
            Footwork.solve(points, 7, foot.add(0, .15, 0), 0);
            assertEquals(.15, points[10].y - foot.y, 1e-6);
            assertEquals(.3515625, points[7].distanceTo(points[8]), 1e-6);
            assertEquals(.2783203125, points[8].distanceTo(points[9]), 1e-6);
        }
    }

    @Test
    void supportStaysInWorldSpace() {
        for (double speed : new double[] {.1, .216, .28}) {
            var gait = new Footwork();
            int intervals = 0;
            for (int i = 0; i < 60; i++) {
                var root = new Vec3(0, 0, i * speed);
                gait.tick(Guard.DART, root, 0, false, p -> 0);
                if (i < 10) continue;
                for (int k = 0; k < 2; k++) {
                    if ((gait.support() & (1 << k)) == 0) continue;
                    intervals++;
                    Vec3 lock = null;
                    for (int frame = 0; frame <= 3; frame++) {
                        double partial = frame / 3.;
                        var at = root.add(0, 0, (partial - 1) * speed);
                        var points =
                                gait.draw(at, 0, 0, partial, false, i + partial, null, 0).points();
                        var foot = at.add(points[10 + k * 7]);
                        if (lock == null) lock = foot;
                        assertEquals(0, lock.distanceTo(foot), .005);
                    }
                }
            }
            org.junit.jupiter.api.Assertions.assertTrue(intervals >= 8);
        }
    }

    @Test
    void changingDirectionDoesNotAccelerateTheFeet() {
        var gait = new Footwork();
        for (int i = 0; i < 300; i++) {
            double prior = gait.cycles;
            gait.tick(Guard.LONG, new Vec3(i * .24, 0, .38 * Math.sin(i)), 0, false, p -> 0);
            org.junit.jupiter.api.Assertions.assertTrue((gait.cycles - prior) * 40 <= 4.000001);
        }
    }

    @Test
    void levelBootAndRigidBones() {
        for (var guard : Guard.values()) {
            var gait = new Footwork();
            gait.tick(guard, Vec3.ZERO, 0, false, p -> 0);
            var a = gait.draw(Vec3.ZERO, 0, 0, 1, false, 0, null, 0).points();
            assertEquals(guard.span, a[9].distanceTo(a[16]), .001);
            assertEquals(.606, a[7].distanceTo(a[9]), .001);
            assertEquals(Footwork.ANKLE, a[9].y, .0001);
            assertEquals(0, a[10].y, .0001);
        }
    }

    @Test
    void allDirectionsKeepWorldSupport() {
        for (int i = 0; i < 8; i++) {
            var gait = new Footwork();
            Vec3[] last = null;
            for (int tick = 0; tick < 50; tick++) {
                var root = new Vec3(0, 0, tick * .215).yRot((float) (Math.PI * i / 4));
                gait.tick(Guard.SWORD, root, 0, false, p -> 0);
                var pose = gait.draw(root, 0, 0, 1, false, tick, null, 0);
                var a = pose.points();
                for (int k = 0; k < 2; k++) {
                    int h = 7 + k * 7;
                    assertEquals(Footwork.THIGH, a[h].distanceTo(a[h + 1]), .0001);
                    assertEquals(Footwork.SHIN, a[h + 1].distanceTo(a[h + 2]), .0001);
                    a[h + 2] = root.add(a[h + 2]);
                    if (tick > 10 && (gait.support() & (1 << k)) != 0)
                        assertEquals(0, last[h + 2].distanceTo(a[h + 2]), .002);
                }
                last = a;
            }
            assertEquals(4.9, gait.cycles, .001);
        }
    }

    @Test
    void samplingIsIndependentOfFrameCount() {
        var slow = new Footwork();
        var fast = new Footwork();
        for (int tick = 0; tick < 70; tick++) {
            var root = new Vec3(Math.min(32, tick) * .15, 0, 0);
            float yaw = (float) (tick <= 32 ? 0 : Math.min(1.57, (tick - 32) * .1));
            for (var gait : new Footwork[] {slow, fast})
                gait.tick(Guard.STAFF, root, yaw, false, v -> v.x > 5 ? .5 : 0);
            for (int i = 0; i < 6; i++) fast.draw(root, yaw, 0, i / 6., false, tick, null, 0);
            var a = slow.draw(root, yaw, 0, 1, false, tick, null, 0);
            var b = fast.draw(root, yaw, 0, 1, false, tick, null, 0);
            org.junit.jupiter.api.Assertions.assertArrayEquals(a.points(), b.points());
        }
    }

    @Test
    void quarterTurnFinishesWithBothBootsInTheNewGuard() {
        var gait = new Footwork();
        gait.tick(Guard.SWORD, Vec3.ZERO, 0, false, p -> 0);
        float angle = (float) Math.PI / 2;
        for (int tick = 0; tick < 40; tick++)
            gait.tick(Guard.SWORD, Vec3.ZERO, angle, false, p -> 0);
        var pose = gait.draw(Vec3.ZERO, angle, 0, 1, false, 40, null, 0);
        assertEquals(
                0,
                pose.points()[16].subtract(0, Footwork.ANKLE, 0).distanceTo(Guard.SWORD.front),
                .01);
        assertEquals(
                0,
                pose.points()[9]
                        .subtract(0, Footwork.ANKLE, 0)
                        .distanceTo(Guard.SWORD.front.scale(-1)),
                .01);
    }

    @Test
    void stepUnderTheLeadFoot() {
        var gait = new Footwork();
        gait.tick(Guard.DART, Vec3.ZERO, 0, false, p -> p.z > 0 ? .5 : 0);
        var a = gait.draw(Vec3.ZERO, 0, 0, 1, false, 0, null, 0).points();
        assertEquals(.5, a[17].y, .001);
        assertEquals(0, a[10].y, .001);
    }

    @Test
    void takeoffCarriesBothFeetWithoutAPhantomPlant() {
        var gait = new Footwork();
        gait.tick(Guard.HAMMER, Vec3.ZERO, 0, false, p -> 0);
        var from = gait.draw(Vec3.ZERO, 0, 0, 1, false, 0, null, 0).points();
        var jump = new Vec3(.12, .42, .46);
        gait.tick(Guard.HAMMER, jump, 0, false, p -> 0, false);
        assertEquals(0, gait.support());
        var to = gait.draw(jump, 0, 0, 1, false, 0, null, 0).points();
        for (int i : new int[] {0, 10, 17}) assertEquals(0, from[i].distanceTo(to[i]), .0001);
    }
}
