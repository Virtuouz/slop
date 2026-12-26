package io.github.virtuouz.slop.combat.impl.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Movements of a whole body: their files, how they follow each other, and how two meet. */
class BodyMovesTest {
    private static final BodyFile FALLS =
            read(
                    """
                    {"still": {"seconds": 1, "repeats": false, "keys": [
                      {"at": 0, "hips": [0, 0, 0], "chest": [0, 0, 0]},
                      {"at": 0.5, "hips": [0, -4, 0], "chest": [40, 0, 0]},
                      {"at": 1, "hips": [0, -10, -4], "chest": [80, 0, 0]}]}}
                    """);
    private static final BodyFile LIES =
            read(
                    """
                    {"pose": {"hips": [0, -10, -4], "chest": [76, 0, 0], "hand": [5, 2, 13]},
                     "blend_seconds": 0.4,
                     "still": {"seconds": 2, "keys": [
                      {"at": 0, "chest": [78, 0, 0]}, {"at": 0.5, "chest": [72, 0, 0]}]},
                     "moving": {"blocks": 0.8, "keys": [
                      {"at": 0, "hand": [5, 2, 15]}, {"at": 0.6, "hand": [6, 2, 7]},
                      {"at": 0.8, "hand": [7, 5, 11]}]},
                     "spent": {"seconds": 4, "keys": [{"at": 0, "head": [80, 0, 0]}]}}
                    """);
    private static final BodyFile KNEELS =
            read(
                    """
                    {"pose": {"hips": [0, -4, 0], "chest": [60, 0, 0], "waist": [20, 0], "face": 1,
                      "touch": [1, 1], "hand": [3, 8, 11], "other_hand": [-3, 8, 11],
                      "foot": [3, 2, -7], "other_foot": [-3, 0, 4]},
                     "still": {"seconds": 2, "keys": [{"at": 0, "hand": [3, 8, 12]},
                      {"at": 0.5, "hand": [3, 9, 11]}]}}
                    """);

    private static BodyFile read(String json) {
        return BodyFile.read(JsonParser.parseString(json).getAsJsonObject());
    }

    private static double one(double[] pose, BodyChannel channel, int n) {
        return pose[channel.at() + n];
    }

    /** How far any number moves between two moments, places and angles alike. */
    private static double jump(double[] from, double[] to) {
        double most = 0;
        for (int i = 0; i < from.length; i++) {
            most = Math.max(most, Math.abs(to[i] - from[i]));
        }
        return most;
    }

    @Test
    void itBeginsOverWhatTheBodyDidBefore() {
        BodyClock clock = new BodyClock();
        clock.tick(1, null, 0, 0, 0);
        assertFalse(clock.shows());
        clock.tick(2, FALLS, 2, 0, 0);
        assertTrue(clock.shows());
        assertEquals(0, clock.amount(2), 1.0E-9);
        double before = 0;
        for (int tick = 3; tick < 10; tick++) {
            clock.tick(tick, FALLS, 2, 0, 0);
            assertTrue(clock.amount(tick + 0.5) >= before && clock.amount(tick) - before < 0.4);
            before = clock.amount(tick + 0.5);
        }
        assertEquals(1, before, 1.0E-9);
    }

    @Test
    void whoComesIntoSightLateIsAlreadyThere() {
        BodyClock clock = new BodyClock();
        clock.tick(100, LIES, 40, 0.5, 0);
        assertEquals(1, clock.amount(100), 1.0E-9);
        assertEquals(40, one(clock.at(100), BodyChannel.HEAD, 0), 1.0E-6);
    }

    @Test
    void oneMovementGoesOverIntoTheNextWithoutAJump() {
        // In the middle of the fall, where the body is fast.
        for (int at = 3; at < 24; at++) {
            BodyClock clock = new BodyClock();
            for (int tick = 0; tick <= at; tick++) {
                clock.tick(tick, FALLS, 0, 0, 0);
            }
            double[] before = clock.at(at + 0.9);
            double[] last = clock.at(at + 0.99);
            clock.tick(at + 1, KNEELS, at + 1, 0, 0);
            double[] then = clock.at(at + 1);
            double[] after = clock.at(at + 1.09);
            assertTrue(jump(last, then) < 0.12, at + ": it jumps by " + jump(last, then));
            for (int i = 0; i < then.length; i++) {
                double was = (last[i] - before[i]) / 0.09;
                double is = (after[i] - then[i]) / 0.09;
                assertEquals(was, is, 1.6, at + ": number " + i + " goes on at another pace");
            }
        }
    }

    @Test
    void brokenOffItEndsStandingAndIsGone() {
        BodyClock clock = new BodyClock();
        for (int tick = 0; tick < 30; tick++) {
            clock.tick(tick, KNEELS, 0, 0, 0);
        }
        double[] last = clock.at(29.99);
        clock.tick(30, null, 0, 0, 0);
        assertTrue(jump(last, clock.at(30)) < 0.1, "It jumps as it is broken off");
        for (int tick = 31; tick < 45; tick++) {
            clock.tick(tick, null, 0, 0, 0);
        }
        assertFalse(clock.shows());
    }

    @Test
    void brokenOffAndBegunAgainItNeverJumps() {
        BodyClock clock = new BodyClock();
        double[] last = null;
        double shown = 0;
        for (int tick = 0; tick < 120; tick++) {
            BodyFile file = tick % 7 < 3 ? KNEELS : tick % 11 < 5 ? LIES : null;
            clock.tick(tick, file, tick - tick % 7, 0, 0);
            if (!clock.shows()) {
                last = null;
                continue;
            }
            if (last != null) {
                assertTrue(jump(last, clock.at(tick)) < 1, "A jump in tick " + tick);
                assertEquals(shown, clock.amount(tick), 0.03);
            }
            last = clock.at(tick + 0.999);
            shown = clock.amount(tick + 0.999);
        }
    }

    @Test
    void crawlingGoesByTheWayAndNotByTheClock() {
        BodyClock clock = new BodyClock();
        int tick = 0;
        for (; tick < 40; tick++) {
            clock.tick(tick, LIES, 0, 0, 0.04);
        }
        // 40 times 0.04 blocks are two rounds: the hand is where it reaches out.
        assertEquals(15, one(clock.at(tick), BodyChannel.HAND, 2), 1.0E-6);
        clock.tick(tick, LIES, 0, 0, -0.08);
        assertTrue(one(clock.at(tick + 1), BodyChannel.HAND, 2) < 14, "Backward it goes back");
        for (; tick < 80; tick++) {
            clock.tick(tick, LIES, 0, 0, 0);
        }
        assertEquals(13, one(clock.at(tick), BodyChannel.HAND, 2), 1.0E-6);
    }

    @Test
    void aRoundHasNoSeam() {
        double end = LIES.moving().length();
        assertTrue(jump(LIES.moving().at(end - 1.0E-4), LIES.moving().at(end + 1.0E-4)) < 0.02);
        assertTrue(jump(LIES.still().at(39.99), LIES.still().at(40.01)) < 0.02);
        assertArrayEquals(FALLS.still().at(20), FALLS.still().at(500), 1.0E-9);
    }

    @Test
    void aLeftHandedPlayerIsTheMirrorImage() {
        double[] pose = KNEELS.still().at(7);
        Figure right = Figure.of(pose, 1, false, 0, 0, null);
        Figure left = Figure.of(pose, -1, false, 0, 0, null);
        Vector3f a = Skeleton.fist(right.hand(), -1);
        Vector3f b = Skeleton.fist(left.hand(), 1);
        assertEquals(0, a.distance(new Vector3f(b).mul(-1, 1, 1)), 0.01);
        assertEquals(0, right.blade().distance(new Vector3f(left.blade()).mul(-1, 1, 1)), 0.01);
        OwnHands own = OwnHands.of(pose, 1, true);
        OwnHands other = OwnHands.of(pose, -1, true);
        assertEquals(
                0,
                own.main().fist().distance(new Vector3f(other.main().fist()).mul(-1, 1, 1)),
                1.0E-5);
    }

    @Test
    void bothArmsReachWhereTheyAreDrawn() {
        double[] pose = KNEELS.still().at(0);
        for (boolean slim : new boolean[] {false, true}) {
            float aside = slim ? 0.5F : 1;
            Figure body = Figure.of(pose, 1, slim, 0, 0, null);
            Vector3f hand = Skeleton.fist(body.hand(), -aside);
            assertEquals(0, hand.distance(-3, 24 - 8, -12), 0.6, "The hand is at " + hand);
        }
    }

    @Test
    void handsFindTheOtherOneFromEverywhere() {
        double[] pose = KNEELS.still().at(0);
        for (int from = 0; from < 360; from += 15) {
            // Nearer they stand on the other one, and there is no way to face.
            for (float far = 0.75F; far <= 1.4F; far += 0.3F) {
                Vector3f way =
                        new Vector3f(
                                far * (float) Math.sin(Math.toRadians(from)),
                                0,
                                far * (float) Math.cos(Math.toRadians(from)));
                Staging.Other other = new Staging.Other(way, 90, 0.4F);
                Staging staging = Staging.of(pose, 200, 1, 1, 1, other);
                assertTrue(staging.shift().length() <= Staging.MOST + 1.0E-4, "Drawn too far away");
                Vector3f body = staging.meeting().body();
                assertEquals(0, body.x, 0.05, "They don't face the other one from " + from);
                Figure figure = Figure.of(pose, 1, false, 0, 0, staging.meeting());
                Vector3f fist = Skeleton.fist(figure.hand(), -1);
                double off = fist.distance(-3, 24 - 8, -body.z - 1);
                assertTrue(off < 4.5, off + " pixels are missing from " + from + ", " + far);
            }
        }
    }

    @Test
    void nobodyIsDrawnElsewhereWithoutRoom() {
        Staging.Other other = new Staging.Other(new Vector3f(1.6F, 0, 0.4F), 0, 0.4F);
        double[] pose = KNEELS.still().at(0);
        assertEquals(0, Staging.of(pose, 0, 1, 1, 0, other).shift().length(), 1.0E-6);
        assertTrue(Staging.of(pose, 0, 1, 1, 1, other).shift().length() > 0.3);
        assertNull(Staging.of(pose, 0, 1, 1, 1, null).meeting());
    }

    @Test
    void twoWhoTakeEachOthersHandMeet() {
        double[] pose = BodyChannel.standing();
        pose[BodyChannel.FACE.at()] = 1;
        pose[BodyChannel.CLASP.at() + 1] = 1;
        pose[BodyChannel.CHEST.at()] = 30;
        pose[BodyChannel.CHEST.at() + 1] = 16;
        pose[BodyChannel.OTHER_HAND.at()] = 0;
        pose[BodyChannel.OTHER_HAND.at() + 1] = 15;
        pose[BodyChannel.OTHER_HAND.at() + 2] = Meeting.AHEAD;
        for (float far : new float[] {1.2F, 1.6F, 2}) {
            Vector3f way = new Vector3f(far, 0, 0);
            Vector3f one = hand(pose, way);
            Vector3f two = hand(pose, new Vector3f(way).negate()).add(way);
            assertTrue(one.distance(two) < 0.12, far + ": they miss by " + one.distance(two));
        }
    }

    /** Where the other hand is, in blocks from the player's feet. */
    private static Vector3f hand(double[] pose, Vector3f way) {
        Staging staging = Staging.of(pose, 0, 1, 1, 1, new Staging.Other(way, 0, 1.62F));
        Figure figure = Figure.of(pose, 1, false, 0, 0, staging.meeting());
        Vector3f fist = Skeleton.fist(figure.other(), 1);
        return new Vector3f(-fist.x, 24 - fist.y, fist.z)
                .div(Staging.PIXELS)
                .rotateY((float) Math.toRadians(180 - staging.yaw()))
                .add(staging.shift());
    }

    @Test
    void aMistakeInAFileIsNamed() {
        assertMistake("{}", "\"still\"");
        assertMistake("{\"stil\": 1}", "no \"stil\"");
        assertMistake("{\"still\": {\"keys\": [{\"at\": 0}]}}", "\"seconds\"");
        assertMistake("{\"still\": {\"seconds\": 1, \"keys\": []}}", "a list of poses");
        assertMistake(
                "{\"still\": {\"seconds\": 1, \"keys\": [{\"at\": 0, \"hip\": 1}]}}", "\"hip\"");
        assertMistake(
                "{\"still\": {\"seconds\": 1, \"keys\": [{\"at\": 0, \"hips\": [1, 2]}]}}",
                "needs 3 numbers");
        assertMistake(
                "{\"still\": {\"seconds\": 1, \"keys\": [{\"at\": 0.5}, {\"at\": 0.2}]}}",
                "key 2 must come after");
        assertMistake("{\"still\": {\"seconds\": 1, \"keys\": [{\"at\": 1}]}}", "1 is 0 again");
        assertMistake("{\"pose\": {\"look\": 7}, \"still\": {}}", "from -1.0 to 1.0");
    }

    private static void assertMistake(String json, String says) {
        String message = assertThrows(JsonParseException.class, () -> read(json)).getMessage();
        assertTrue(message.contains(says), message);
    }
}
