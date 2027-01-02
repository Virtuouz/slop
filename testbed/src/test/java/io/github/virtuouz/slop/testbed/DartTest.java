package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DartTest {
    @Test
    void routeSurvivesLateTrackingAndStopsAtEitherLanding() {
        var route = new DartFrame.Route(Vec3.ZERO, new Vec3(0, 0, 5), new Vec3(0, 0, 8), 7);
        var packet =
                new DartFrame(
                        1,
                        true,
                        DartFrame.HOOK,
                        Vec3.ZERO,
                        Vec3.ZERO,
                        DartMotion.STAB,
                        24,
                        9,
                        route);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            DartFrame.CODEC.encode(buf, packet);
            assertEquals(packet, DartFrame.CODEC.decode(buf));
        } finally {
            buf.release();
        }
        assertEquals(route.front(), route.at(7, false));
        assertEquals(route.back(), route.at(15, true));
        double z = 0;
        for (int i = 0; i <= 45; i++) {
            double next = route.at(i / 3., true).z;
            org.junit.jupiter.api.Assertions.assertTrue(next >= z && next <= 8);
            z = next;
        }
    }

    @Test
    void allFiveCutsReturnToTheSameGrip() {
        for (int i = 1; i <= 5; i++) {
            var start = DartCut.at(i, DartMotion.SHORT_LINKS[i - 1]);
            var end = DartCut.at(i, DartMotion.SHORT_LINKS[i]);
            assertEquals(0, start.grip().distanceTo(end.grip()), 1e-6);
            assertEquals(0, start.tip().distanceTo(end.tip()), 1e-6);
            var through = DartCut.at(i, DartMotion.CONTACT[i - 1]);
            org.junit.jupiter.api.Assertions.assertTrue(through.tip().x < 0);
        }
    }

    @Test
    void blendingTurnsTheForearmWithItsRopeSocket() {
        var a = DartMotion.SHORT.at(13);
        var b = DartMotion.STAB.at(25);
        for (int i = 0; i <= 12; i++) {
            var v = a.mix(b, i / 12.).points();
            assertEquals(.293, v[5].distanceTo(v[6]), .002);
            assertEquals(.293, v[12].distanceTo(v[13]), .002);
            assertEquals(v[6], v[24]);
            assertEquals(v[13], v[19]);
        }
    }

    @Test
    void shortHasTheNewContacts() {
        for (int t : DartMotion.CONTACT) {
            var pose = Guard.cut(t, DartMotion.SHORT.at(t)).points();
            assertEquals(t == 37 ? 2.23 : 1.98, pose[18].z, .01);
            assertEquals(0, pose[6].distanceTo(pose[24]), .002);
            assertEquals(0, pose[13].distanceTo(pose[19]), .002);
        }
    }

    @Test
    void stanceAndCadence() {
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[] {13, 18, 25, 29, 37}, DartMotion.CONTACT);
        for (int i = 1; i <= 4; i++) assertEquals(12 + 9 * (i - 1), DartMotion.LONG.start(i));
        assertEquals(40, DartMotion.manualTime(15));
        assertEquals(30, DartMotion.manualTime(0));
        for (var clip : new DartMotion[] {DartMotion.SHORT, DartMotion.LONG}) {
            var pose = clip.at(0);
            assertEquals(
                    1.13, pose.points()[10].subtract(pose.points()[17]).horizontalDistance(), .005);
            var q = pose.rotations()[1];
            double angle =
                    Math.toDegrees(
                            Math.atan2(
                                    2 * (q.x * q.z - q.w * q.y), 1 - 2 * (q.y * q.y + q.z * q.z)));
            assertEquals(clip == DartMotion.LONG ? 69 : 59, angle, .5);
            for (int i = 0; i <= 72; i++) {
                var sample = clip.at(i / 3.).points();
                for (int toe : new int[] {10, 17})
                    assertEquals(
                            0, sample[toe].subtract(pose.points()[toe]).horizontalDistance(), .002);
            }
        }
    }

    @Test
    void retreatKeepsEachSupportUntilTheOtherBootLands() {
        var clip = DartMotion.MANUAL;
        for (int i = 90; i <= 132; i++) {
            int toe = i <= 108 ? 10 : 17;
            var plant = clip.at(36).points()[toe];
            assertEquals(
                    0, plant.subtract(clip.at(i / 3.).points()[toe]).horizontalDistance(), .001);
        }
    }

    @Test
    void cadenceAndWrap() {
        assertEquals(9, DartTrial.period(true));
        assertEquals(6, DartTrial.period(false));
        assertEquals(1, DartTrial.next(4, true, false));
        assertEquals(5, DartTrial.next(4, false, false));
        assertEquals(1, DartTrial.next(5, false, false));
        assertEquals(1, DartTrial.next(3, true, true));
    }

    @Test
    void tipWinsInsideTickAndPassingDartIsWeaker() {
        var box = new AABB(-.05, 0, 1.4, .05, .1, 1.5);
        var start = new Vec3(0, 0, 1);
        var end = new Vec3(0, 0, 3);
        assertEquals(6, DartShot.damage(box, Vec3.ZERO, Vec3.ZERO, start, end, false));
        assertEquals(2, DartShot.damage(box, Vec3.ZERO, Vec3.ZERO, end, start, true));
        assertEquals(
                2,
                DartShot.damage(
                        box, Vec3.ZERO, Vec3.ZERO, end.add(-1, 0, 0), end.add(1, 0, 0), false));
        assertEquals(
                0, DartShot.damage(box.move(1, 0, 0), Vec3.ZERO, Vec3.ZERO, start, end, false));
    }

    @Test
    void lateObserverNeedsOnlyTheCurrentInterval() {
        var packet = new DartFrame(14, true, 3, new Vec3(2, 3, 4), new Vec3(4, 5, 6));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            DartFrame.CODEC.encode(buffer, packet);
            var joined = DartFrame.CODEC.decode(buffer);
            assertEquals(packet, joined);
            assertEquals(new Vec3(3, 4, 5), joined.tip(.5));
        } finally {
            buffer.release();
        }
    }

    @Test
    void exits() {
        assertEquals(DartHook.Exit.FRONT, DartHook.choice(0));
        assertEquals(DartHook.Exit.LEFT_ARC, DartHook.choice(DartHook.LEFT));
        assertEquals(DartHook.Exit.RIGHT_ARC, DartHook.choice(DartHook.RIGHT));
        assertEquals(DartHook.Exit.OVER, DartHook.choice(DartHook.JUMP));
        assertEquals(DartHook.Exit.STAB, DartHook.choice(DartHook.ATTACK | DartHook.JUMP));
    }

    @Test
    void socketsAndReel() {
        for (var clip : DartMotion.values())
            for (int i = 0; i < 47 * 3; i++) {
                var a = clip.at(i / 3.).points();
                assertEquals(0, a[19].distanceTo(a[13]), .003);
                assertEquals(0, a[24].distanceTo(a[6]), .003);
                assertEquals(.42, a[18].distanceTo(a[42]), .003);
                double length = 0;
                for (int j = 20; j < 43; j++) length += a[j].distanceTo(a[j - 1]);
                org.junit.jupiter.api.Assertions.assertTrue(length <= 12.01);
            }
    }
}
