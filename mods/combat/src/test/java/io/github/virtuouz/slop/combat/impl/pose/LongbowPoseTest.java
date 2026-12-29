package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.DrawnBow.Stance;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class LongbowPoseTest {
    private static final int FULL = 25;
    private static final int LIFTED = 13;
    private static final DrawnBow.Shape SHORT =
            new DrawnBow.Shape(22f / 64, 10f / 64, 16f / 64, 3f / 64);
    private static final DrawnBow.Shape LONG =
            new DrawnBow.Shape(24f / 64, 7.5f / 64, 22f / 64, 3f / 64, Stance.LONG);
    // Longbow, Ribcage, Harp, Spine and Gallows, in pixels of their pictures: the string at rest,
    // its way back, and where its lower end is at full draw.
    private static final float[][] SHAPES = {
        {7.5f, 22, 15.5f}, {14, 16, 17}, {17, 13, 17}, {10, 20, 16}, {15, 15, 16}
    };
    private static final Vector3f TARGET = new Vector3f(0, 0, -20);

    private static BowPose at(float ticks, float since, float last) {
        return BowPose.at(Stance.LONG, ticks, FULL, FULL + 20, since, last);
    }

    /** Draw for 60 ticks, let go and return. */
    private static BowPose whole(float t) {
        return t <= 60 ? at(t, 100, 0) : at(0, t - 60, 60);
    }

    private static DrawnBow.Shape shape(float[] limbs) {
        return new DrawnBow.Shape(24f / 64, limbs[0] / 64, limbs[1] / 64, 3f / 64, Stance.LONG);
    }

    private static Vector3f nock(float[] limbs, BowPose.Hands hands, float pull) {
        // The picture moves by whole pixels.
        float string = limbs[0] + Math.round(limbs[1] * pull);
        return new Vector3f(hands.grip())
                .fma(string * hands.width() / 64, hands.back())
                .fma(3 * hands.width() / 64, hands.up());
    }

    @Test
    void theArrowComesIntoTheSightsAndStays() {
        for (float[] limbs : SHAPES)
            for (int side : new int[] {-1, 1}) {
                double before = 180;
                for (float t = 0; t <= 60; t += .1f) {
                    var move = at(t, 100, 0);
                    var hands = move.own(side, shape(limbs));
                    var tail = nock(limbs, hands, move.pull());
                    var way = new Vector3f(hands.back()).negate();
                    double angle = Math.toDegrees(way.angle(new Vector3f(TARGET).sub(tail)));
                    assertTrue(angle <= before + .05, "Swings away at " + t);
                    before = angle;
                    if (t >= LIFTED) assertTrue(angle < 2, "Misses at " + t);
                }
            }
    }

    @Test
    void fromOutsideItPointsAlongTheLookWithTheStringInTheFist() {
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {false, true})
                for (float yaw : new float[] {-1.5f, 0, 1.5f})
                    for (int degrees = -90; degrees <= 90; degrees += 15)
                        for (float t = 5; t <= 60; t += .5f) {
                            float pitch = (float) Math.toRadians(degrees);
                            var archer = at(t, 100, 0).outside(side, slim, yaw, pitch, LONG);
                            var hands = archer.hands();
                            var look = new Vector3f(0, 0, -1).rotateX(pitch).rotateY(yaw);
                            var arrow = new Vector3f(hands.back()).negate();
                            if (t >= LIFTED) assertTrue(Math.toDegrees(arrow.angle(look)) < 2);
                            float aside = slim ? .5f : 1;
                            var string = Skeleton.fist(archer.string(), -side * aside);
                            String where = " at " + t + ", pitch " + degrees + ", yaw " + yaw;
                            assertTrue(string.distance(hands.draw()) < .15, "String" + where);
                            var grip = Skeleton.fist(archer.bow(), side * aside).add(hands.up());
                            assertTrue(grip.distance(hands.grip()) < .05, "Grip" + where);
                        }
    }

    @Test
    void nothingJumpsThroughAShotAndTheWayBack() {
        for (int side : new int[] {-1, 1})
            for (boolean transfer : new boolean[] {false, true}) {
                BowPose.Hands own = null;
                BowPose.Hands other = null;
                for (float t = 0; t <= 80; t += .1f) {
                    var move = whole(t);
                    var a = move.own(side, LONG, 0, transfer);
                    var b = move.outside(side, false, 0, 0, LONG, transfer).hands();
                    if (own != null) {
                        assertTrue(own.grip().distance(a.grip()) < .06, "Own grip at " + t);
                        assertTrue(own.draw().distance(a.draw()) < .1, "Own string at " + t);
                        assertTrue(other.grip().distance(b.grip()) < 1.3, "Grip at " + t);
                        assertTrue(other.draw().distance(b.draw()) < 1.6, "String at " + t);
                        assertTrue(other.up().angle(b.up()) < .12, "Turns at " + t);
                    }
                    own = a;
                    other = b;
                }
            }
    }

    @Test
    void bothArmsStayOnTheirSidesAndOffTheCrosshair() {
        var screen = new Matrix4f().perspective((float) Math.toRadians(70), 16f / 9, .05f, 100);
        for (int side : new int[] {-1, 1})
            for (boolean slim : new boolean[] {false, true})
                for (float t = 0; t <= 80; t += .2f) {
                    var move = whole(t);
                    var hands = move.own(side, LONG, (float) Math.sin(t * .4));
                    var bow = move.arm(hands, side, slim, true);
                    var string = move.arm(hands, side, slim, false);
                    var grip = screen.transformProject(new Vector3f(bow.fist()));
                    var draw = screen.transformProject(new Vector3f(string.fist()));
                    assertTrue(side * (draw.x - grip.x) > .06f, "Fists cross at " + t);
                    float middle = (grip.x + draw.x) / 2;
                    BowHandsTest.checkArm(
                            bow, hands.grip(), hands.up(), -side, middle, screen.m00(), t);
                    BowHandsTest.checkArm(
                            string, hands.draw(), hands.up(), side, middle, screen.m00(), t);
                    assertTrue(!BowHandsTest.blocks(string, bow.fist()), "Grip hidden at " + t);
                    for (var arm : new OwnArm[] {bow, string})
                        for (var quad : arm.quads())
                            for (var corner : quad.corners())
                                assertTrue(corner.y < .04f * corner.z, "Sleeve at " + t);
                    if (move.lift() < 1 || t > 60) continue;
                    // The stave passes beside the crosshair, where the short bow's does too.
                    float height = -hands.grip().y / hands.up().y;
                    var at = new Vector3f(hands.grip()).fma(height, hands.up());
                    float gap = -side * at.x / -at.z;
                    assertTrue(gap < -.03f || gap > .03f, "Stave over the target at " + t);
                }
    }

    /** The point of the stance: the string hand waits and the bow travels. */
    @Test
    void theBowGoesOutWhereTheShortBowsStringComesBack() {
        for (int side : new int[] {-1, 1}) {
            float[] bow = new float[2];
            float[] string = new float[2];
            for (int i = 0; i < 2; i++) {
                var shape = i == 0 ? SHORT : LONG;
                var from = BowPose.at(shape.stance(), 8 + 5 * i, 25, 45, 100, 0);
                var to = BowPose.at(shape.stance(), 25, 25, 45, 100, 0);
                var a = from.outside(side, false, 0, 0, shape).hands();
                var b = to.outside(side, false, 0, 0, shape).hands();
                bow[i] = a.grip().distance(b.grip());
                string[i] = a.draw().distance(b.draw());
            }
            assertTrue(bow[0] < 2 * string[0], "Short " + bow[0] + " " + string[0]);
            assertTrue(bow[1] > 2 * string[1], "Long " + bow[1] + " " + string[1]);
            // Drawn to the ear, not to the cheek.
            var drawn = at(FULL, 100, 0).outside(side, false, 0, 0, LONG);
            Vector3f ear = drawn.hands().draw().sub(drawn.figure().body().at());
            assertTrue(ear.z > -1 && side * -ear.x > 4 && ear.y < 1, "Anchor " + ear);
        }
    }

    @Test
    void theBowStaysClearOfTheLegs() {
        for (float[] limbs : SHAPES)
            for (int side : new int[] {-1, 1})
                for (float t = 5; t <= 60; t++) {
                    var move = at(t, 100, 0);
                    var archer = move.outside(side, false, 0, 0, shape(limbs));
                    var hands = archer.hands();
                    float pixel = hands.width() / 64;
                    float string = limbs[0] + limbs[1] * move.pull();
                    float end = limbs[0] + (limbs[2] - limbs[0]) * move.pull();
                    // Down the lower limb and the lower half of the string.
                    for (float down = 0; down <= 1; down += .05f) {
                        float limb = down * down * end;
                        float cord = string + (end - string) * down;
                        for (float along : new float[] {limb, cord}) {
                            var point =
                                    new Vector3f(hands.grip())
                                            .fma(-29 * down * pixel, hands.up())
                                            .fma(along * pixel, hands.back());
                            for (var leg :
                                    new Limb[] {
                                        archer.figure().foot(), archer.figure().otherFoot()
                                    })
                                for (float y = 0; y <= 12; y += .5f)
                                    assertTrue(
                                            leg.point(new Vector3f(0, y, 0)).distance(point) > 3,
                                            "Through a leg at " + t);
                        }
                    }
                }
    }

    @Test
    void theLowerEndNeverTouchesTheFloor() {
        for (float t = 0; t <= 80; t += .5f)
            for (int side : new int[] {-1, 1}) {
                var hands = whole(t).outside(side, false, 0, 0, LONG).hands();
                float low = hands.grip().y - 30 * hands.width() / 64 * hands.up().y;
                assertTrue(low < 24, "Floor at " + t + ": " + low);
            }
    }
}
