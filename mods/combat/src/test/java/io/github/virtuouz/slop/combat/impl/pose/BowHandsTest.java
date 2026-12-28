package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
                                for (boolean transfer : new boolean[] {false, true})
                                    track(side, slim, aspect, fov, pitch, full, transfer);
    }

    private static void track(
            int side,
            boolean slim,
            float aspect,
            int fov,
            float pitch,
            int full,
            boolean transfer) {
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
            var hands = move.own(side, SHORT, (float) Math.sin(t * .4), transfer);
            var bow = move.arm(hands, side, slim, true, transfer);
            var string = move.arm(hands, side, slim, false);
            if (t == 0) {
                assertTrue(side * hands.grip().x * (transfer ? 1 : -1) > .15f);
                assertTrue(hands.back().z > .9f);
                if (transfer) assertEquals(0, hands.grip().distance(hands.draw()), .0001);
            }
            var scale = hands.model().getScale(new Vector3f());
            assertEquals(1.8f, scale.x, .00001f);
            assertEquals(scale.x, scale.y, .00001f);
            assertEquals(scale.x, scale.z, .00001f);
            Vector3f grip = hand.transformProject(new Vector3f(bow.fist()));
            Vector3f draw = hand.transformProject(new Vector3f(string.fist()));
            assertTrue(side * (draw.x - grip.x) > .06f, "Fists at " + t);
            if (last != null) {
                assertTrue(last.distance(draw) < .15, "String hand jumps at " + t);
                assertTrue(lastGrip.distance(grip) < .08, "Bow hand jumps at " + t);
            }
            lastGrip = grip;
            last = draw;
            // A vertical line between the hands must separate both sleeves back to the elbows.
            float divider = (grip.x + draw.x) / 2;
            checkArm(
                    bow,
                    transfer && move.take() < 1 ? null : hands.grip(),
                    hands.up(),
                    -side,
                    divider,
                    hand.m00(),
                    t);
            checkArm(string, hands.draw(), hands.up(), side, divider, hand.m00(), t);
            assertTrue(
                    !blocks(string, bow.fist()) && !blocks(bow, string.fist()),
                    "Fist covered at " + t);
            // The front of the drawing hand must stay behind the stave in the bow's plane.
            if (!transfer || move.reach() == 1)
                for (var point : string.quads().getLast().corners())
                    assertTrue(
                            new Vector3f(point).sub(hands.grip()).dot(hands.back()) > .04f,
                            "Through bow at " + t);
            Vector3f tail = hand.transformProject(new Vector3f(hands.draw()));
            assertTrue(side * (tail.x - grip.x) >= 0, "Nock at " + t);
            if (move.pull() == 1 && t <= 54) {
                assertTrue(
                        side * tail.x > .2 && side * tail.x < .85 && tail.y < -.4 && tail.y > -1);
                // The arrow spawns below the eye in world coordinates, even when looking up.
                Vector3f at = camera.transformPosition(new Vector3f(0, 0, -.82f));
                at.y -= .1f;
                Vector3f offset =
                        hands.flight(view.transformPosition(new Vector3f(at)), world.m11());
                at.add(camera.transformDirection(offset));
                world.transformProject(view.transformPosition(at));
                assertTrue(Math.abs(tail.x * at.y - tail.y * at.x) < .0001);
                visible(hands, bow, string);
                // The short stave's bent notches in bows.mjs, measured from the grip in pixels.
                Matrix4f screen = new Matrix4f(hand).mul(hands.model());
                Vector3f upper =
                        screen.transformProject(new Vector3f(13.236f / 64, 16.676f / 64, 0));
                Vector3f lower =
                        screen.transformProject(new Vector3f(13.236f / 64, -16.676f / 64, 0));
                assertTrue((Math.min(1, upper.y) - Math.max(-1, lower.y)) / 2 >= .45f);
                // Distance from the grip to the chord between notches, in units of half height.
                Vector3f middle = hand.transformProject(new Vector3f(hands.grip()));
                float chord =
                        lower.x + (upper.x - lower.x) * (middle.y - lower.y) / (upper.y - lower.y);
                assertTrue(side * aspect * (chord - middle.x) > .14f);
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
            if (contact != null && face.skin())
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
    void theSupportHandTakesTheGripFromTheMainHandBeforeTheDraw() {
        for (int main : new int[] {-1, 1})
            for (boolean slim : new boolean[] {false, true})
                for (boolean transfer : new boolean[] {false, true}) {
                    Vector3f before = null;
                    for (int frame = 0; frame <= 700; frame++) {
                        float t = frame / 10f;
                        var pose =
                                t <= 54
                                        ? BowPose.at(t, 16, 36, 100, 0)
                                        : BowPose.at(0, 16, 36, t - 54, 54);
                        var a = pose.outside(main, slim, 0, 0, SHORT, transfer);
                        var hands = a.hands();
                        boolean passing = transfer && pose.take() < 1;
                        float aside = main * (slim ? .5f : 1);
                        Vector3f fist =
                                passing
                                        ? Skeleton.fist(a.string(), -aside)
                                        : Skeleton.fist(a.bow(), aside);
                        fist.fma(passing ? 1 - 3 * pose.take() : 1, hands.up());
                        assertTrue(fist.distance(hands.grip()) < .01f, "Lost grip at " + t);
                        if (t == 0) assertTrue(hands.grip().x * main * (transfer ? -1 : 1) > 4);
                        if (before != null)
                            assertTrue(before.distance(hands.grip()) < 1, "Jump at " + t);
                        before = hands.grip();
                        var scale = hands.model().getScale(new Vector3f());
                        assertEquals(22.5f, scale.x, .0001f);
                        assertEquals(scale.x, scale.y, .0001f);
                        assertEquals(scale.x, scale.z, .0001f);
                    }
                }
    }

    @Test
    void theFistComesToTheNearCheekWithTheElbowBehind() {
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {true, false})
                for (int t = 16; t <= 54; t++) {
                    var a = BowPose.at(t, 16, 36, 100, 0).outside(side, slim, 0, 0, SHORT);
                    var fist = Skeleton.fist(a.string(), -side * (slim ? .5f : 1));
                    var elbow = a.string().point(new Vector3f(0, 4, 0));
                    assertTrue(-side * fist.x > 2.5f && -side * fist.x < 5);
                    assertTrue(Math.abs(fist.y - a.figure().body().at().y) < 2);
                    assertTrue(elbow.z > fist.z);
                    assertTrue(Math.abs(elbow.y - a.string().at().y) < 1.5);
                    assertTrue(a.bow().at().z < a.string().at().z - 8);
                    assertTrue(Math.abs(a.bow().bend().angle()) < Math.toRadians(30));
                    assertTrue(
                            a.figure().foot().point(new Vector3f(0, 12, 0)).z
                                    < a.figure().otherFoot().point(new Vector3f(0, 12, 0)).z);
                    // From the front, the upper limb leans out past the cheek.
                    Vector3f top =
                            new Vector3f(a.hands().grip())
                                    .fma(22 * a.hands().width() / 64, a.hands().up());
                    assertTrue(-top.x * side > 4);
                }
    }
}
