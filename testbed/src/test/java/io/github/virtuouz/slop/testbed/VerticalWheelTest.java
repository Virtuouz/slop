package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class VerticalWheelTest {
    @Test
    void theCuttingEndGoesLeftUpRightThenDownOnReturn() {
        assertTrue(edge(465).z > .8);
        assertTrue(edge(467).y < -.8);
        assertTrue(edge(468).z < -.8);
        assertTrue(edge(469).y > .8);
        assertTrue(edge(470).z > .6);
    }

    private static Vector3f edge(int frame) {
        return new VerticalWheel(frame).sample().hook().turn().transform(new Vector3f(0, 1, 0));
    }

    @Test
    void passesOnEdgeWithTheAxleAcrossTheView() {
        var scene = Scene.load("s05");
        var eye = scene.view(18).eye();
        var hook = new VerticalWheel(446).sample().hook();
        var normal = hook.turn().transform(new Vector3f(0, 0, 1));
        assertEquals(1, Math.abs(normal.x), .0001);
        assertEquals(eye.x, hook.at().x * VerticalWheel.PIXEL, .01);
        assertTrue(hook.turn().transform(new Vector3f(0, 1, 0)).y > 0);
    }

    @Test
    void theSameSocketLeavesAndRejoinsTheFist() {
        for (int i = 419 * 8; i <= 496 * 8; i++) {
            float f = i / 8f;
            var shot = new VerticalWheel(f).sample();
            var hand = Skeleton.fist(shot.knight().right(), -1);
            float gap = hand.distance(shot.hook().at());
            if (f <= 442 || f >= 475) assertEquals(0, gap, .001);
            if (f >= 446 && f <= 469) assertTrue(gap > 60);
        }
        for (int f : new int[] {442, 475}) {
            var key = new VerticalWheel(f).sample().hook();
            for (float delta : new float[] {-.001f, .001f}) {
                var near = new VerticalWheel(f + delta).sample().hook();
                assertTrue(key.at().distance(near.at()) < .05);
                assertTrue(Math.abs(key.turn().dot(near.turn())) > .99999);
            }
        }
    }
}
