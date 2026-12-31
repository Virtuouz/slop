package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BeamEscapeTest {
    @Test
    void launchSeparatesFromCast() {
        var scene = Scene.load("s22");
        assertEquals(scene.end(), scene.time(71), 1e-9);
        var p = BeamEscape.RUNNER;
        var frozen = p.pose(2066).get("hips").at();
        assertTrue(frozen.y < -65);
        assertTrue(p.pose(2056).get("hips").at().y > -8);
        assertTrue(p.pose(2072).get("hips").at().distance(frozen) > 35);
        assertTrue(p.pose(2083).get("hips").at().y > -10);
        for (int f = 2013; f <= 2086; f++) {
            var lead = p.pose(f);
            var cast = BeamEscape.KNIGHT.pose(f);
            assertTrue(cast.get("hips").at().y > -30);
            assertEquals(lead.get("hand_r").at(), lead.get("blade_r").at());
            assertEquals(lead.get("hand_l").at(), lead.get("blade_l").at());
            assertEquals(cast.get("hand_r").at(), cast.get("blade_r").at());
        }
    }
}
