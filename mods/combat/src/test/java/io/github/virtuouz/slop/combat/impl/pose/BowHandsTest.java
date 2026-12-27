package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import org.joml.Intersectionf;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BowHandsTest {
    private static final DrawnBow.Shape SHORT =
            new DrawnBow.Shape(22f / 64, 10f / 64, 16f / 64, 3f / 64);
    private static final Vector3f EYE = new Vector3f();

    @Test
    void theForearmsStayApartAndTheKnucklesMeetTheStringAndGrip() {
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {true, false})
                for (float aspect : new float[] {16f / 9, 21f / 9})
                    for (int fov : new int[] {30, 70, 110})
                        for (float pitch : new float[] {-90, 0, 90})
                            for (int full : new int[] {14, 16})
                                track(side, slim, aspect, fov, pitch, full);
    }

    private static void track(
            int side, boolean slim, float aspect, int fov, float pitch, int full) {
        // Minecraft draws the hands at 70 degrees, then the projectile in the world.
        var hand = new Matrix4f().perspective((float) Math.toRadians(70), aspect, .05f, 100);
        var world = new Matrix4f().perspective((float) Math.toRadians(fov), aspect, .05f, 100);
        var camera = new Matrix4f().rotationX((float) Math.toRadians(pitch));
        var view = new Matrix4f(camera).invert();
        Vector3f last = null;
        Vector3f lastGrip = null;
        for (int frame = 0; frame <= 350; frame++) {
            float t = frame / 5f;
            var move =
                    t <= 54
                            ? BowPose.at(t, full, full + 20, 100, 0)
                            : BowPose.at(0, full, full + 20, t - 54, 54);
            var hands = move.own(side, SHORT, (float) Math.sin(t * .4));
            var bow = move.arm(hands, side, slim, true);
            var string = move.arm(hands, side, slim, false);
            Vector3f grip = hand.transformProject(new Vector3f(bow.fist()));
            Vector3f draw = hand.transformProject(new Vector3f(string.fist()));
            assertTrue(side * (grip.x - draw.x) > .06f, "Fists at " + t);
            if (last != null) {
                assertTrue(last.distance(draw) < .15, "String hand jumps at " + t);
                assertTrue(lastGrip.distance(grip) < .08, "Bow hand jumps at " + t);
            }
            lastGrip = grip;
            last = draw;
            // A vertical line between the hands must separate both sleeves back to the elbows.
            float divider = (grip.x + draw.x) / 2;
            checkArm(bow, hands.grip(), hands.up(), side, divider, hand.m00(), t);
            checkArm(string, hands.draw(), hands.up(), -side, divider, hand.m00(), t);
            assertTrue(
                    !blocks(string, bow.fist()) && !blocks(bow, string.fist()),
                    "Fist covered at " + t);
            // The front of the drawing hand must stay behind the stave in the bow's plane.
            for (var point : string.quads().getLast().corners())
                assertTrue(
                        new Vector3f(point).sub(hands.grip()).dot(hands.back()) > .04f,
                        "Through bow at " + t);
            Vector3f tail = hand.transformProject(new Vector3f(hands.draw()));
            assertTrue(side * (grip.x - tail.x) >= 0, "Nock at " + t);
            if (move.pull() == 1 && t <= 54) {
                assertTrue(Math.abs(tail.x) < .14 && tail.y < -.5 && tail.y > -1);
                // The arrow spawns below the eye in world coordinates, even when looking up.
                Vector3f at = camera.transformPosition(new Vector3f(0, 0, -.82f));
                at.y -= .1f;
                Vector3f offset =
                        hands.flight(view.transformPosition(new Vector3f(at)), world.m11());
                at.add(camera.transformDirection(offset));
                world.transformProject(view.transformPosition(at));
                assertTrue(Math.abs(tail.x * at.y - tail.y * at.x) < .0001);
                visible(hands, bow, string);
            }
        }
    }

    private static void checkArm(
            OwnArm arm,
            Vector3f contact,
            Vector3f up,
            int side,
            float divider,
            float scale,
            float t) {
        var along = arm.forearm();
        assertTrue(Math.abs(along.dot(up)) < Math.sin(Math.toRadians(28)));
        Vector3f elbow = new Vector3f(arm.fist()).fma(-.64f, along);
        assertTrue(elbow.y < arm.fist().y && elbow.x * side > 0 && elbow.z > arm.fist().z);
        for (var face : arm.quads()) {
            if (face.skin())
                assertTrue(
                        new Vector3f(contact).sub(face.corners()[0]).dot(face.normal()) < .0001,
                        "Contact at " + t);
        }
        // Project all four edges of the closed block at the wrist and elbow. Test before
        // dividing by depth, since the elbow can extend behind the eye.
        for (var corner : arm.quads().getLast().corners())
            for (float distance : new float[] {.1f, .64f}) {
                Vector3f v = new Vector3f(corner).fma(-(.1125f + distance), along);
                assertTrue(side * (v.x * scale + v.z * divider) > 0, "Sleeve at " + t);
            }
    }

    // Sample equal lengths in the picture, accounting for perspective and the hand in front.
    private static void visible(BowPose.Hands h, OwnArm bow, OwnArm string) {
        Vector3f tip = new Vector3f(h.draw()).fma(-31 * h.width() / 64, h.back());
        int clear = 0;
        for (int i = 0; i <= 20; i++) {
            float t = (float) i / 20;
            float f = t * tip.z / (h.draw().z * (1 - t) + t * tip.z);
            Vector3f point = new Vector3f(tip).lerp(h.draw(), f);
            boolean hidden = blocks(string, point) || blocks(bow, point);
            if (i == 0) assertTrue(!hidden, "Arrow tip");
            if (!hidden) clear++;
        }
        assertTrue(clear >= 11, "Visible shaft samples " + clear);
    }

    private static boolean blocks(OwnArm arm, Vector3f point) {
        for (var q : arm.quads()) {
            if (q.skin()) continue;
            Vector3f[] c = q.corners();
            for (int i = 1; i <= 2; i++) {
                float hit =
                        Intersectionf.intersectRayTriangle(EYE, point, c[0], c[i], c[i + 1], 1e-7f);
                if (hit > 0 && hit < 1) return true;
            }
        }
        return false;
    }

    @Test
    void theFistComesToTheNearCheekWithTheElbowBehind() {
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {true, false})
                for (int t = 16; t <= 54; t++) {
                    var a = BowPose.at(t, 16, 36, 100, 0).outside(side, slim, 0, 0, SHORT);
                    var fist = Skeleton.fist(a.string(), side * (slim ? .5f : 1));
                    var elbow = a.string().point(new Vector3f(0, 4, 0));
                    assertTrue(side * fist.x > 2.5f && side * fist.x < 5);
                    assertTrue(Math.abs(fist.y - a.figure().body().at().y) < 2);
                    assertTrue(elbow.z > fist.z);
                    // From the front, even the top of the stave clears the opposite eye.
                    Vector3f top =
                            new Vector3f(a.hands().grip())
                                    .fma(22 * a.hands().width() / 64, a.hands().up());
                    assertTrue(top.x * side > 0);
                }
    }
}
