package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BowAimTest {
    private static final DrawnBow.Shape SHORT =
            new DrawnBow.Shape(22f / 64, 10f / 64, 16f / 64, 3f / 64);
    private static final Vector3f TARGET = new Vector3f(0, 0, -20);

    // Measure the shaft in the model, including the step between pictures of the draw.
    private static Vector3f nock(BowPose.Hands hands, float pull) {
        float pixel = hands.width() / 64;
        return new Vector3f(hands.grip())
                .fma(pixel * (10 + Math.round(16 * pull)), hands.back())
                .fma(pixel * 3, hands.up());
    }

    private static Vector3f tip(BowPose.Hands hands, Vector3f nock) {
        return new Vector3f(nock).fma(-31 * hands.width() / 64, hands.back());
    }

    @Test
    void raiseIntoTheSightsAndStayThereThroughShakeAndRelease() {
        for (int side : new int[] {-1, 1})
            for (int full : new int[] {14, 16}) {
                double previous = 180;
                for (int frame = 0; frame <= 540; frame++) {
                    float ticks = frame / 10f;
                    var move = BowPose.at(ticks, full, full + 20, 100, 0);
                    var hands = move.own(side, SHORT);
                    Vector3f nock = nock(hands, move.pull());
                    Vector3f way = tip(hands, nock).sub(nock).normalize();
                    double angle = Math.toDegrees(way.angle(new Vector3f(TARGET).sub(nock)));
                    assertTrue(angle <= previous + .05, "Swings away at " + ticks);
                    previous = angle;
                    if (ticks >= 8) {
                        assertTrue(angle < 2, "Miss at " + ticks);
                        // Even parallel to the look would pass the angular test. Require
                        // convergence.
                        Vector3f at = new Vector3f(nock).fma((-20 - nock.z) / way.z, way);
                        assertTrue(at.distance(TARGET) < .001f);
                        assertTrue(Math.toDegrees(way.angle(new Vector3f(0, 0, -1))) < 2);
                        var release = BowPose.at(0, full, full + 20, 0, ticks).own(side, SHORT);
                        assertTrue(release.back().distance(hands.back()) < .001f);
                    }
                    assertEquals(0, hands.up().dot(hands.back()), 1e-5);
                    assertTrue(hands.up().y > Math.cos(Math.toRadians(20)));
                }
            }
    }

    @Test
    void theWholeWeaponAndBothSleevesClearTheCrosshair() {
        for (int side : new int[] {-1, 1})
            for (float step : new float[] {-1, 0, 1})
                for (boolean transfer : new boolean[] {false, true})
                    for (int frame = 0; frame <= 700; frame++) {
                        float ticks = frame / 10f;
                        var move =
                                ticks <= 54
                                        ? BowPose.at(ticks, 16, 36, 100, 0)
                                        : BowPose.at(0, 16, 36, ticks - 54, 54);
                        var hands = move.own(side, SHORT, step, transfer);
                        // A separating line through the picture puts even the thickest fittings
                        // outside a central circle. All points of the box lie between its corners.
                        Vector3f normal = new Vector3f(hands.up()).cross(hands.back());
                        Vector3f screen = new Vector3f(normal.x, normal.y, 0).normalize().mul(side);
                        // During the transfer the whole bounding box can also pass below the sight.
                        boolean resting = true;
                        boolean below = true;
                        boolean beside = true;
                        for (float x : new float[] {-22, 42})
                            for (float y : new float[] {-32, 32})
                                for (float z : new float[] {-3.5f, 3.5f}) {
                                    Vector3f corner =
                                            new Vector3f(hands.back())
                                                    .mul(x)
                                                    .fma(y, hands.up())
                                                    .fma(z, normal)
                                                    .mul(hands.width() / 64)
                                                    .add(hands.grip());
                                    resting &= corner.dot(screen) < .04f * corner.z;
                                    below &= corner.y < .04f * corner.z;
                                    beside &= corner.dot(screen) > -.04f * corner.z;
                                }
                        assertTrue(
                                beside || move.lift() < .2f && (resting || below),
                                "Bow at " + ticks);
                        for (boolean slim : new boolean[] {false, true})
                            for (boolean bow : new boolean[] {true, false})
                                for (var quad : move.arm(hands, side, slim, bow, transfer).quads())
                                    for (Vector3f corner : quad.corners())
                                        assertTrue(
                                                corner.y < .04f * corner.z, "Sleeve at " + ticks);
                    }
    }

    @Test
    void aTurnedHeadAndSteepAimStillPutTheArrowAlongTheLook() {
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {false, true})
                for (float yaw : new float[] {-1.5f, 0, 1.5f})
                    for (int degrees = -90; degrees <= 90; degrees += 15)
                        for (int frame = 0; frame <= 96; frame++) {
                            float pitch = (float) Math.toRadians(degrees);
                            float t = frame / 2f;
                            var move = BowPose.at(t, 16, 36, 100, 0);
                            var archer = move.outside(side, slim, yaw, pitch, SHORT);
                            var hands = archer.hands();
                            var nock = nock(hands, move.pull());
                            var arrow = tip(hands, nock).sub(nock).normalize();
                            var look = new Vector3f(0, 0, -1).rotateX(pitch).rotateY(yaw);
                            if (t >= 8) {
                                assertTrue(Math.toDegrees(arrow.angle(look)) < 2);
                                assertTrue(
                                        Math.toDegrees(
                                                        arrow.angle(
                                                                archer.figure()
                                                                        .head()
                                                                        .transform(
                                                                                new Vector3f(
                                                                                        0, 0, -1))))
                                                < 2);
                            }
                            if (t >= 5) {
                                Vector3f fist =
                                        Skeleton.fist(archer.string(), -side * (slim ? .5f : 1));
                                assertTrue(
                                        fist.distance(hands.draw()) < .1,
                                        "String at " + t + " pitch " + degrees);
                            }
                        }
    }

    @Test
    void theArrowLeavesTheStringOnScreenEvenWhenTheWorldAndHandsHaveDifferentFieldsOfView() {
        for (int side : new int[] {-1, 1})
            for (float aspect : new float[] {16f / 9, 4f / 3})
                for (int degrees : new int[] {30, 70, 110})
                    for (float ticks : new float[] {14, 16, 35, 42, 48}) {
                        var pose = BowPose.at(ticks, 16, 36, 100, 0);
                        var hands = pose.own(side, SHORT);
                        // GameRenderer.renderItemInHand always starts from 70 degrees.
                        Matrix4f hand = perspective(70, aspect);
                        Matrix4f world = perspective(degrees, aspect);
                        Vector3f nock = nock(hands, pose.pull());
                        Vector3f tip = hand.transformProject(tip(hands, nock));
                        Vector3f tail = hand.transformProject(nock);
                        Vector3f grip = hand.transformProject(new Vector3f(hands.grip()));
                        assertTrue(grip.x * side > .06 && grip.x * side < .35);
                        assertTrue(grip.y < -.1 && grip.y > -.6);
                        assertTrue(tail.y < grip.y && tail.y > -1);
                        assertEquals(0, tail.x * tip.y - tail.y * tip.x, 1e-5);
                        Vector3f arrow = new Vector3f(0, -.1f, -.82f);
                        Vector3f flying =
                                world.transformProject(arrow.add(hands.flight(arrow, world.m11())));
                        assertEquals(0, tail.x * flying.y - tail.y * flying.x, 1e-5);
                        assertTrue(flying.y > tail.y && flying.y < 0);
                        assertEquals(
                                0, hands.flight(new Vector3f(0, -.1f, -5), world.m11()).length());
                    }
    }

    @Test
    void theCameraCanPitchAllTheWayUpOrDownDuringAStep() {
        for (int side : new int[] {-1, 1})
            for (float pitch : new float[] {-90, -40, 0, 40, 90})
                for (float step : new float[] {-1, -.5f, 0, .5f, 1}) {
                    var move = BowPose.at(44, 16, 36, 100, 0);
                    var hands = move.own(side, SHORT, step);
                    var camera =
                            new Quaternionf().rotationYXZ(1.2f, (float) Math.toRadians(pitch), 0);
                    Vector3f tail = nock(hands, move.pull());
                    Vector3f point = camera.transform(tip(hands, tail));
                    camera.transform(tail);
                    Vector3f look = camera.transform(new Vector3f(TARGET)).sub(tail);
                    assertTrue(Math.toDegrees(point.sub(tail).angle(look)) < 2);
                }
    }

    private static Matrix4f perspective(int degrees, float aspect) {
        return new Matrix4f().perspective((float) Math.toRadians(degrees), aspect, .05f, 100);
    }
}
