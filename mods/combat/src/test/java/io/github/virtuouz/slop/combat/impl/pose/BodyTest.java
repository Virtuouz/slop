package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Drawn animations: their files, their blending, and limbs that reach and feet that stand. */
class BodyTest {
    private static final AnimationSet SET =
            read(
                    """
                    {"ready": {"hand": [7, 12, 3], "blade": [0, -20]},
                     "fight": {"hand": [6, 16, 4], "blade": [-10, 50], "hips": [0, -2, 0]},
                     "light": [
                       [{"at": 0, "hand": [11, 21, -2], "blade": [100, 50]},
                        {"at": 1, "hand": [3, 17, 11], "blade": [0, 0], "hips": [0, -3, 2]},
                        {"at": 1.3, "blade": [-110, -30]},
                        {"at": 2, "hand": [-3, 15, 7], "blade": [-120, -20]}],
                       [{"at": 0, "hand": [-3, 14, 6], "blade": [-130, -30]},
                        {"at": 1, "hand": [6, 18, 12], "blade": [0, 5]},
                        {"at": 2, "hand": [11, 22, 1], "blade": [105, 55]}]],
                     "heavy": [{"at": -1, "hand": [7, 17, 3]}, {"at": 0, "hand": [10, 20, -4]},
                               {"at": 1, "hand": [4, 16, 13]}],
                     "block": {"hand": [2, 19, 8], "blade": [-78, 26]}}
                    """);

    private static AnimationSet read(String json) {
        return AnimationSet.read(JsonParser.parseString(json).getAsJsonObject());
    }

    private static double[] numbers(double[] pose, Channel channel) {
        double[] numbers = new double[channel.size()];
        System.arraycopy(pose, channel.at(), numbers, 0, numbers.length);
        return numbers;
    }

    @Test
    void aKeyIsReachedExactlyAtItsTime() {
        Track first = SET.light(0);
        assertArrayEquals(new double[] {3, 17, 11}, numbers(first.at(1), Channel.HAND));
        assertArrayEquals(new double[] {-110, -30}, numbers(first.at(1.3), Channel.BLADE));
        // The hand has no key there and is on its way.
        double hand = numbers(first.at(1.3), Channel.HAND)[0];
        assertTrue(hand < 3 && hand > -3, "hand " + hand);
        // What no key mentions stays as in a fight, and the combo starts over after its end.
        assertArrayEquals(
                numbers(SET.fight(), Channel.REAR_FOOT), numbers(first.at(1), Channel.REAR_FOOT));
        assertSame(first, SET.light(2));
    }

    @Test
    void aMovementNeverGoesPastItsKeys() {
        double most = -200;
        double last = 200;
        for (double t = -1; t <= 2; t += 0.01) {
            double at = numbers(SET.light(0).at(t), Channel.BLADE)[0];
            assertTrue(at <= last + 1.0E-9, "turned back at " + t);
            most = Math.max(most, at);
            last = at;
        }
        assertEquals(100, most, 1.0E-9);
        assertEquals(-120, last, 0.01);
    }

    @Test
    void aBrokenFileSaysWhatIsWrong() {
        assertSays("{}", "\"light\" must be a list of attacks");
        assertSays("{\"light\": [[]]}", "light attack 1 must be a list of keys");
        assertSays("{\"light\": [[{\"hand\": [0, 0, 0]}]]}", "light attack 1, key 1 needs an");
        assertSays("{\"light\": [[{\"at\": 3}]]}", "from -1 to 2");
        assertSays("{\"light\": [[{\"at\": 1}, {\"at\": 1}]]}", "key 2 must come after");
        assertSays("{\"light\": [[{\"at\": 1, \"hand\": [0, 1]}]]}", "\"hand\" needs 3 numbers");
        assertSays("{\"light\": [[{\"at\": 1, \"elbow\": 1}]]}", "there is no \"elbow\"");
        assertSays("{\"light\": [[{\"at\": 1, \"hand\": [0, 900, 1]}]]}", "900.0 is more than");
        assertSays("{\"lite\": []}", "there is no \"lite\"");
        assertSays("{\"ready\": 1, \"light\": [[{\"at\": 1}]]}", "ready must be an object");
    }

    private static void assertSays(String json, String what) {
        String said = assertThrows(JsonParseException.class, () -> read(json)).getMessage();
        assertTrue(said.contains(what), said);
    }

    /** Whatever interrupts whatever, no part of the body jumps or stops dead. */
    @Test
    void nothingJumpsWhenOneMovementTakesOver() {
        for (int at = 0; at <= 16; at++) {
            for (int what = 0; what < 5; what++) {
                BodyMotion body = new BodyMotion();
                body.use(0, SET);
                double[] last = null;
                for (int tick = 1; tick < 45; tick++) {
                    body.tick(tick, false);
                    if (tick == 5) {
                        body.swing(tick, 0, false, 5, 12.5);
                    }
                    if (tick == 5 + at) {
                        double[] before = body.at(tick);
                        interrupt(body, tick, what);
                        assertNear(before, body.at(tick), 1.0E-6, "tick " + tick + " by " + what);
                    }
                    for (int part = 0; part < 20; part++) {
                        double[] pose = body.at(tick + part / 20.0);
                        if (last != null) {
                            assertNear(last, pose, 9, "tick " + tick + " by " + what);
                        }
                        last = pose;
                    }
                }
                double[] stance = body.at(45);
                if (what != 3 && what != 1) {
                    assertNear(SET.fight(), stance, 2, "back in the stance after " + what);
                }
            }
        }
    }

    private static void interrupt(BodyMotion body, int tick, int what) {
        switch (what) {
            case 0 -> body.swing(tick, 1, false, 5, 12.5);
            case 1 -> body.hold(tick, tick, 1, true, 6);
            case 2 -> body.stop(tick);
            case 3 -> body.block(tick, true);
            default -> body.correct(tick, 1, false, 6, 14);
        }
    }

    // Places in pixels, and directions, which are in degrees, a tenth of that.
    private static void assertNear(double[] a, double[] b, double most, String when) {
        for (Channel channel : Channel.values()) {
            boolean turns =
                    channel == Channel.BLADE
                            || channel == Channel.VIEW_BLADE
                            || channel == Channel.TURN
                            || channel == Channel.LEAN;
            for (int i = 0; i < channel.size(); i++) {
                int n = channel.at() + i;
                double step = Math.abs(a[n] - b[n]) * (turns ? 0.1 : 1);
                assertTrue(step <= most, when + ": " + channel + " by " + step);
            }
        }
    }

    @Test
    void theModelsAnglesTurnAsTheRotationDoes() {
        Vector3f point = new Vector3f(3, 5, -7);
        for (int i = 0; i < 4000; i++) {
            float y = i % 4 == 0 ? (float) (Math.PI / 2) : i * 0.71F;
            Quaternionf turn = new Quaternionf().rotationZYX(i * 1.3F, y, i * 0.37F);
            Vector3f angles = Limb.angles(turn);
            Quaternionf again = new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
            float off =
                    turn.transform(new Vector3f(point))
                            .distance(again.transform(new Vector3f(point)));
            assertTrue(off < 0.06F, i + ": off by " + off);
        }
    }

    @Test
    void aLimbReachesItsPlace() {
        Vector3f root = new Vector3f(-5, 2, 0);
        Vector3f pole = new Vector3f(-0.8F, 0.8F, 0.5F);
        for (int i = 0; i < 200; i++) {
            Vector3f way =
                    new Vector3f((float) Math.sin(i), (float) Math.cos(i * 1.7), -0.6F)
                            .normalize(4.8F + 3.6F * (i % 10) / 10F);
            if (way.angle(pole) > Math.toRadians(150)) {
                // Straight away from where the elbow should point, it can point anywhere.
                continue;
            }
            Vector3f goal = new Vector3f(root).add(way);
            Limb arm = Skeleton.arm(root, goal, pole, -1);
            Vector3f fist = arm.point(new Vector3f(-1, Skeleton.ARM, 0));
            assertTrue(fist.distance(goal) < 0.35F, i + ": off by " + fist.distance(goal));
            // The elbow is on the side it should be.
            Vector3f elbow = arm.point(new Vector3f(0, 4, 0)).sub(root);
            Vector3f across = new Vector3f(way).normalize();
            elbow.sub(across.mul(elbow.dot(across)));
            assertTrue(elbow.dot(pole) > -0.05F, i + ": elbow inside out");
        }
    }

    @Test
    void aFootThatIsDownStandsStill() {
        // Sneaking, walking, sprinting, strafing and walking backward, in blocks a tick.
        double[][] ways = {
            {0, 0.065}, {0, 0.216}, {0, 0.28}, {0.216, 0}, {0, -0.216}, {0.15, 0.15}
        };
        for (double[] way : ways) {
            Gait gait = new Gait();
            for (int tick = 0; tick < 40; tick++) {
                gait.tick(way[0], way[1], 0, 0, true, false, false);
            }
            double worst = 0;
            int down = 0;
            Vector3f[] last = null;
            for (int tick = 0; tick < 30; tick++) {
                gait.tick(way[0], way[1], 0, 0, true, false, false);
                for (int part = 0; part < 4; part++) {
                    Vector3f[] feet = feet(gait.at(part / 4.0));
                    for (int foot = 0; last != null && foot < 2; foot++) {
                        // Only where the sole is on the ground at both times.
                        if (feet[foot].y > 23.8F && last[foot].y > 23.8F) {
                            down++;
                            double quarter = Gait.PIXELS / 4;
                            double x = feet[foot].x - last[foot].x - way[0] * quarter;
                            double z = feet[foot].z - last[foot].z - way[1] * quarter;
                            worst = Math.max(worst, Math.hypot(x, z));
                        }
                    }
                    last = feet;
                }
            }
            assertTrue(down > 20, way[0] + ", " + way[1] + ": the feet are never down");
            assertTrue(worst < 0.5, way[0] + ", " + way[1] + ": slides by " + worst);
        }
    }

    // Where the soles' lowest points are.
    private static Vector3f[] feet(Gait.Step step) {
        Skeleton all = Skeleton.of(SET.ready(), step, 1, 0, 0, false, 1);
        return new Vector3f[] {sole(all.front()), sole(all.rear())};
    }

    private static Vector3f sole(Limb leg) {
        Vector3f middle = leg.point(new Vector3f(0, 12, 0));
        float low = middle.y;
        for (int i = 0; i < 4; i++) {
            low = Math.max(low, leg.point(new Vector3f((i & 1) * 4 - 2, 12, (i & 2) * 2 - 2)).y);
        }
        return new Vector3f(middle.x, low, middle.z);
    }

    @Test
    void theFeetStandWhileTheBodyTurns() {
        Gait gait = new Gait();
        gait.tick(0, 0, 0, 0, true, false, false);
        for (int tick = 1; tick <= 4; tick++) {
            gait.tick(0, 0, 0, tick * 5, true, false, false);
        }
        assertEquals(-20, gait.at(1).frontTurn(), 1.0E-6);
        for (int tick = 0; tick < 12; tick++) {
            gait.tick(0, 0, 0, 40, true, false, false);
        }
        assertEquals(0, gait.at(1).frontTurn(), 1.0E-6);
        assertEquals(0, gait.at(1).rearTurn(), 1.0E-6);
    }

    @Test
    void aLongBladeStaysOutOfTheGround() {
        Vector3f down = new Vector3f(0.3F, 0.7F, -0.6F).normalize();
        Vector3f raised = Skeleton.above(new Vector3f(down), 9, 26);
        assertEquals(1, raised.length(), 1.0E-3);
        assertEquals(9, raised.y * 26, 1.0E-3);
        assertEquals(down.x / down.z, raised.x / raised.z, 1.0E-3);
        assertEquals(down, Skeleton.above(new Vector3f(down), 9, 10));
    }

    @Test
    void theShippedAnimationsAreWhole() throws Exception {
        String at = "/assets/slop_combat/slop_combat/animation/sword.json";
        try (var in = BodyTest.class.getResourceAsStream(at)) {
            AnimationSet sword = read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            // As many as the sword's moveset has.
            Track[] tracks = {sword.light(0), sword.light(1), sword.light(2), sword.heavy()};
            Gait gait = new Gait();
            for (Track track : tracks) {
                for (double time = -1; time <= 2; time += 0.05) {
                    double[] pose = track.at(time);
                    Skeleton all = Skeleton.of(pose, gait.at(0), 1, 0, 0, false, 1);
                    Vector3f fist = all.hand().point(new Vector3f(-1, 9, 0));
                    double[] hand = numbers(pose, Channel.HAND);
                    Vector3f wanted =
                            new Vector3f(
                                    (float) -hand[0], (float) (24 - hand[1]), (float) -hand[2]);
                    assertTrue(fist.distance(wanted) < 0.5, "out of reach at " + time);
                }
            }
        }
    }

    @Test
    void aLeftHandedPlayerIsTheMirrorImage() {
        Gait gait = new Gait();
        for (double time = 0; time <= 2; time += 0.25) {
            double[] pose = SET.light(0).at(time);
            Skeleton right = Skeleton.of(pose, gait.at(0), 1, 0.4F, 0.2F, false, 1);
            Skeleton left = Skeleton.of(pose, gait.at(0), -1, -0.4F, 0.2F, false, 1);
            mirrored(right.blade(), left.blade());
            mirrored(right.neck(), left.neck());
            mirrored(
                    right.hand().point(new Vector3f(-1, 9, 0)),
                    left.hand().point(new Vector3f(1, 9, 0)));
            mirrored(
                    right.front().point(new Vector3f(0, 12, 0)),
                    left.front().point(new Vector3f(0, 12, 0)));
        }
    }

    private static void mirrored(Vector3f a, Vector3f b) {
        assertEquals(0, new Vector3f(-a.x, a.y, a.z).distance(b), 0.02);
    }
}
