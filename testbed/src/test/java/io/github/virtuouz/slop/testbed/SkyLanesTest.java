package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkyLanesTest {
    @Test
    void cutFindsBothLanesInFlight() {
        Scene scene = Scene.load("s12");
        assertTrue(scene.view(scene.time(44)).eye().z < 3);
        assertTrue(scene.view(scene.time(45)).eye().z > 12);
        for (int side : new int[] {-1, 1}) {
            var lane = SkyLanes.SHOTS.stream().filter(s -> s.side() == side).toList();
            assertTrue(lane.getFirst().release() <= 1118);
            assertTrue(lane.getFirst().impact() > 1118);
            for (var shot : lane) {
                assertEquals(SkyLanes.mouth(shot.release(), side), shot.at(shot.release()));
                assertEquals(0, shot.at(shot.impact()).distanceTo(shot.end()), 1e-8);
            }
        }
        assertTrue(SkyLanes.target(1140, 1).distanceTo(SkyLanes.target(1140, -1)) > .2);
    }

    @Test
    void finalImpactSurvivesTheRimsAndCut() {
        int expiry = SkyLanes.SHOTS.stream().mapToInt(SkyLanes.Shot::expiry).max().orElseThrow();
        assertTrue(expiry > SkyLanes.GONE);
        assertEquals(1187, expiry);
        Scene scene = Scene.load("s12");
        assertEquals(scene.end(), scene.time(expiry - 1073), 1e-8);
    }
}
