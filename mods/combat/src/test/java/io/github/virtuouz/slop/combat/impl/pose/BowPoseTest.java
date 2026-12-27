package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BowPoseTest {
    @Test
    void theStringIsInTheOtherFistFromNockingThroughFullDraw() {
        var shape = new DrawnBow.Shape(22f / 64, 10f / 64, 16f / 64, 3f / 64);
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {false, true}) {
                for (int frame = 50; frame <= 420; frame++) {
                    float t = frame / 10f;
                    var move = BowPose.at(t, 16, 36, 100, 0);
                    var archer = move.outside(side, slim, 0, 0, shape);
                    var hands = archer.hands();
                    var fist = Skeleton.fist(archer.string(), -side * (slim ? .5f : 1));
                    float gap = fist.distance(hands.draw());
                    assertTrue(gap < .1, "Gap at " + t + " of " + gap);
                    assertTrue(Math.abs(hands.up().y) > .98);
                }
            }
    }

    @Test
    void gripsStaySquareThroughThreeShots() {
        var shape = new DrawnBow.Shape(22f / 64, 10f / 64, 16f / 64, 3f / 64);
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {false, true}) {
                BowPose.Hands before = null;
                for (int frame = 0; frame < 900; frame++) {
                    float t = frame / 10f;
                    float since = t < 16 ? 100 : t < 34 ? t - 16 : t < 52 ? t - 34 : t - 52;
                    float draw =
                            t < 16
                                    ? t
                                    : t < 18
                                            ? 0
                                            : t < 34 ? t - 18 : t < 36 ? 0 : t < 52 ? t - 36 : 0;
                    BowPose move = BowPose.at(draw, 16, 36, since, 16);
                    var hands = move.own(side, shape);
                    for (boolean main : new boolean[] {true, false}) {
                        var arm = move.arm(hands, side, slim, main);
                        assertTrue(
                                Math.abs(arm.forearm().dot(hands.up()))
                                        < Math.sin(Math.toRadians(28)),
                                "Wrist at " + t);
                        var elbow = new Vector3f(arm.fist()).fma(-.64f, arm.forearm());
                        assertTrue(
                                elbow.y < arm.fist().y
                                        && elbow.z > arm.fist().z
                                        && elbow.x * side * (main ? -1 : 1) > 0,
                                "Elbow at " + t);
                    }
                    if (before != null) {
                        assertTrue(
                                before.grip().distance(hands.grip()) < .02, "Grip jumps at " + t);
                        assertTrue(
                                before.draw().distance(hands.draw()) < .05, "Draw jumps at " + t);
                    }
                    if (draw >= 6 && since >= 6) {
                        Vector3f nock =
                                new Vector3f(hands.grip())
                                        .fma(
                                                hands.width()
                                                        * (10 + Math.round(move.pull() * 16))
                                                        / 64,
                                                hands.back())
                                        .fma(hands.width() * 3 / 64, hands.up());
                        assertTrue(nock.distance(hands.draw()) < .015, "Lost string at " + t);
                    }
                    before = hands;
                }
            }
        assertEquals(0, BowPose.at(36, 16, 36, 100, 0).shake());
        assertTrue(Math.abs(BowPose.at(44, 16, 36, 100, 0).shake()) > .1);
    }
}
