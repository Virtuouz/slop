package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import org.junit.jupiter.api.Test;

class SecondFlurryTest {
    @Test
    void stageSamplesBothPlayersAndTheirGripsThroughTheHandles() {
        Scene scene = Scene.load("s08");
        assertTrue(scene.time(109) < scene.end());
        assertTrue(scene.time(110) >= scene.end());
        assertEquals(750, 681 + 1.5 * scene.time(69), 1e-6);
        for (float f = 678; f <= 794; f += .25f) {
            for (boolean knight : new boolean[] {false, true}) {
                var joints = SecondFlurry.pose(f, knight);
                for (var joint : joints.values()) {
                    assertTrue(joint.at().isFinite());
                    assertEquals(1, joint.turn().lengthSquared(), .001);
                }
                assertEquals(Skeleton.fist(joints.get("arm_r"), -1), joints.get("blade_r").at());
                if (!knight)
                    assertEquals(Skeleton.fist(joints.get("arm_l"), 1), joints.get("blade_l").at());
            }
        }
    }

    @Test
    void recoilStartsBeforeTheWhipAndKeepsMovingAcrossTheSeam() {
        var scene = Scene.load("s08");
        assertEquals(scene.view(scene.time(68)), scene.view(scene.time(69)));
        float previous = SecondFlurry.pose(749, true).get("hips").at().z;
        for (int f = 750; f <= 774; f++) {
            var s = SecondFlurry.pose(f, true);
            float z = s.get("hips").at().z;
            assertTrue(z > previous);
            previous = z;
            if (f == 757) assertTrue(s.get("head").at().x < s.get("hips").at().x - 9);
        }
    }
}
