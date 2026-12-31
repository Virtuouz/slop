package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BeamRecoveryTest {
    @Test
    void hookCrossesVerticalWithoutLeavingTheFist() {
        for (int f = 2084; f <= 2238; f++) {
            var pose = BeamRecovery.KNIGHT.pose(f);
            var blade = pose.get("blade_r");
            assertEquals(pose.get("hand_r").at(), blade.at());
            var point = blade.turn().transform(new Vector3f(0, 1, 0));
            if (f == 2187) assertTrue(point.x < -.9f);
            if (f == 2191) assertTrue(point.y > .95f);
            if (f == 2195) assertTrue(point.x > .75f);
        }
    }

    @Test
    void mintMovesLeftAfterCoreGoesDark() {
        assertEquals(1, BeamRecovery.core(2144));
        assertEquals(0, BeamRecovery.core(2150));
        assertTrue(BeamRecovery.mintX(2172) > BeamRecovery.mintX(2156));
        assertTrue(BeamRecovery.mintSize(2179) > 0);
        assertEquals(0, BeamRecovery.mintSize(2180));
    }
}
