package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.*;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class DrivenBlendTest {
    @Test
    void releasePreservesMomentumAndSettlesWithoutAnUprightReset() {
        var a = new DrivenBlend(new Vector3f(0, 1, 0), new Quaternionf().rotationX(.9f));
        var b = new DrivenBlend(new Vector3f(.15f, 1, 0), a.rotation());
        var down = new DrivenBlend(new Vector3f(2, .125f, 0), new Quaternionf().rotationX(1.57f));
        for (int duration : new int[] {11, 13}) {
            var prev = b;
            for (int i = 1; i <= duration * 3; i++) {
                var pose = b.release(a, 1f / 3, down, i / 3f, duration);
                if (i == 1) assertEquals(.30f, pose.at().x, .015f);
                assertTrue(pose.at().distance(prev.at()) < .2f);
                assertTrue(pose.rotation().angle() >= .899f);
                prev = pose;
            }
            assertEquals(0, prev.at().distance(down.at()), 1e-5);
        }
    }
}
