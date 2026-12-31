package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SuspensionTest {
    @Test
    void holdThroughBothFlashesThenDive() {
        var scene = Scene.load("s06");
        assertEquals(scene.end(), scene.time(99), 1e-9);
        var player = Suspension.RUNNER;
        var apex = player.pose(533).get("hips").at();
        for (int f = 533; f <= 561; f++) {
            assertEquals(apex, player.pose(f).get("hips").at());
        }
        assertTrue(player.pose(511).get("hips").at().y < -40);
        assertTrue(player.pose(583).get("hips").at().y < -60);
        assertTrue(player.pose(588).get("hips").at().y > -6);
        for (int f = 495; f <= 594; f++) {
            var runner = player.pose(f);
            var knight = Suspension.KNIGHT.pose(f);
            assertEquals(runner.get("hand_r").at(), runner.get("blade_r").at());
            assertEquals(runner.get("hand_l").at(), runner.get("blade_l").at());
            assertEquals(knight.get("hand_r").at(), knight.get("blade_r").at());
        }
    }
}
