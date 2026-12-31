package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OrbitTest {
    @Test
    void departureMarksSurviveTheCameraReversal() {
        var scene = Scene.load("s02");
        var orbit = Orbit.load();
        assertTrue(scene.time(159) < scene.end());
        assertTrue(scene.time(160) >= scene.end());
        var first = orbit.remnants()[0];
        var second = orbit.remnants()[1];
        assertTrue(second[0] < first[1]);
        for (int frame = second[0]; frame < first[1]; frame++) {
            var a = orbit.remnant(first, frame);
            var b = orbit.remnant(second, frame);
            assertEquals(0, a[1]);
            assertEquals(3, a[3]);
            assertEquals(-3, b[1]);
            assertEquals(.25, b[3]);
        }
        assertEquals(0, orbit.remnant(orbit.remnants()[2], 166)[3]);
    }

    @Test
    void packedPosesAndWeaponStayDefinedThroughTheCatch() {
        var orbit = Orbit.load();
        for (var track : new float[][][] {orbit.runner(), orbit.knight()}) {
            var clip = Orbit.pack(track);
            for (int frame = 96; frame <= 255; frame++) {
                for (var limb : clip.pose(frame).values()) {
                    assertTrue(limb.at().isFinite());
                    assertEquals(1, limb.turn().lengthSquared(), .0001);
                }
            }
        }
        assertEquals(0, Orbit.sample(orbit.pole(), 187)[8]);
        assertEquals(1, Orbit.sample(orbit.pole(), 206)[8]);
    }
}
