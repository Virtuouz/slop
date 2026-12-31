package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VaultDrawingTest {
    @Test
    void crossesAboveTheDriveAndReturnsToTheMark() {
        var drawing = VaultDrawing.load();
        var takeoff = drawing.escape(644);
        var landing = drawing.escape(675);
        for (int i = 1; i <= 3; i++) assertEquals(takeoff[i], landing[i], .001);
        assertEquals(0, landing[2], .001);
        assertTrue(drawing.escape(647)[2] < VaultDrawing.sample(drawing.knight(), 647)[2]);
        var runner = drawing.escape(652);
        var knight = VaultDrawing.sample(drawing.knight(), 652);
        assertTrue(runner[3] < knight[3]);
        assertTrue(runner[2] > knight[2] + 1.9);
        assertTrue(drawing.escape(659)[2] > runner[2]);
        assertTrue(drawing.escape(674)[2] > 0);
    }

    @Test
    void playsEveryPictureOnBothRigs() {
        var scene = Scene.load("s07");
        var drawing = VaultDrawing.load();
        var runner = VaultDrawing.figure(drawing.slip());
        var knight = VaultDrawing.figure(drawing.orbit());
        assertEquals(scene.end(), scene.time(87), .00001);
        for (int i = 0; i < 87; i++) {
            float f = (float) (594 + scene.time(i) * 1.5);
            assertEquals(594 + i, f, .00001);
            for (var limb : runner.pose(f).values()) assertTrue(limb.at().isFinite());
            for (var limb : knight.pose(f).values()) assertTrue(limb.at().isFinite());
            assertTrue(VaultDrawing.sample(drawing.pole(), f)[2] > 0);
        }
    }
}
