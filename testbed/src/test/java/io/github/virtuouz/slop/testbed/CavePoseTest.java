package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CavePoseTest {
    @Test
    void oneLandingOnTheShelf() {
        for (double frame = 1609.5; frame < 1636; frame += .5) {
            var pose = CavePose.sample(frame);
            double floor = 24 + pose.lift() * 16;
            double boots = floor - CavePose.heels(pose.body(), pose.pitch());
            double head = floor - CavePose.crown(pose.body(), pose.pitch());
            if (frame < 1625) {
                assertTrue(boots > 0 && head > 0, "early contact " + frame);
            } else {
                assertEquals(0, boots, .001);
                assertEquals(0, head, .001);
                assertEquals(.68, pose.right(), .04);
            }
        }
    }
}
