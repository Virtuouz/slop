package io.github.virtuouz.slop.occupations.client.clip;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClipTest {
    private static final List<String> NAMES =
            List.of(
                    "stand",
                    "walk",
                    "sit",
                    "cheer",
                    "dance",
                    "admire",
                    "guard_stand",
                    "guard_ready",
                    "guard_strike_down",
                    "guard_strike_across",
                    "marksman_stand",
                    "marksman_load",
                    "marksman_aim",
                    "marksman_shot");

    private static Clip file(String name) {
        String path = "/assets/slop_occupations/occupied/clip/" + name + ".json";
        try (InputStream in = ClipTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return Clip.read(
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject());
        } catch (IOException e) {
            throw new AssertionError(path, e);
        }
    }

    private static Clip clip(String json) {
        return Clip.read(JsonParser.parseString(json).getAsJsonObject());
    }

    private static Stance at(Clip clip, float time) {
        Stance stance = new Stance();
        clip.onto(stance, time, 1);
        return stance;
    }

    @Test
    void noClipJumps() {
        for (String name : NAMES) {
            Clip clip = file(name);
            // Over the end too: those that go round have to meet their start.
            float step = clip.length() / 400;
            float[] before = at(clip, 0).angles;
            for (int i = 1; i <= 800; i++) {
                float[] now = at(clip, i * step).angles;
                for (int j = 0; j < now.length; j++) {
                    float moved = Math.abs(now[j] - before[j]);
                    assertTrue(moved < 4, name + " jumps by " + moved + " at " + i * step);
                }
                before = now;
            }
        }
    }

    @Test
    void elbowsAndKneesBendTheRightWay() {
        for (String name : NAMES) {
            Clip clip = file(name);
            for (int i = 0; i <= 100; i++) {
                Stance stance = at(clip, clip.length() * i / 100);
                for (boolean left : new boolean[] {false, true}) {
                    assertTrue(stance.elbow(left) >= 0, name + ": an elbow bends back");
                    assertTrue(stance.knee(left) <= 0, name + ": a knee bends forward");
                }
            }
        }
    }

    /** The game hurts at once and tells players a moment later, so the blade is quick. */
    @Test
    void aStrikeIsThroughAfterThreeTicks() {
        for (String name : List.of("guard_strike_down", "guard_strike_across")) {
            Clip clip = file(name);
            float drawn = at(clip, 0).body(1);
            float through = at(clip, 3).body(1);
            assertTrue(through - drawn > 45, name + " turns by " + (through - drawn));
        }
    }

    /** It goes over into the next without a jump. */
    @Test
    void aStrikeEndsReady() {
        float[] ready = at(file("guard_ready"), 0).angles;
        for (String name : List.of("guard_strike_down", "guard_strike_across")) {
            Clip clip = file(name);
            assertArrayEquals(ready, at(clip, clip.length()).angles, 1, name);
        }
    }

    @Test
    void anAngleNeverGoesBeyondItsKeys() {
        Clip clip =
                clip(
                        "{\"length\": 10, \"keys\": [{\"at\": 0, \"elbow_r\": 0},"
                                + " {\"at\": 2, \"elbow_r\": 90}, {\"at\": 9, \"elbow_r\": 80}]}");
        for (int i = 0; i <= 100; i++) {
            float elbow = at(clip, i / 10F).elbow(false);
            assertTrue(elbow >= 0 && elbow <= 90, "It bends to " + elbow);
        }
        assertEquals(90, at(clip, 2).elbow(false), 1e-3);
        assertEquals(80, at(clip, 100).elbow(false), 1e-3);
    }

    @Test
    void whatNoKeyNamesIsLeftAlone() {
        Stance stance = new Stance();
        stance.add(Stance.Channel.LEFT_ARM, 0, 30);
        clip("{\"length\": 1, \"keys\": [{\"at\": 0, \"arm_r\": [10, 0, 0]}]}").onto(stance, 0, 1);
        assertEquals(30, stance.arm(true, 0));
        assertEquals(10, stance.arm(false, 0));
    }

    @Test
    void aMirrorSwapsTheSides() {
        Stance stance = new Stance();
        stance.add(Stance.Channel.RIGHT_ARM, 0, 40);
        stance.add(Stance.Channel.RIGHT_ARM, 2, 10);
        stance.add(Stance.Channel.LEFT_KNEE, 0, -20);
        stance.add(Stance.Channel.BODY, 1, 15);
        stance.mirror();
        assertEquals(40, stance.arm(true, 0));
        assertEquals(-10, stance.arm(true, 2));
        assertEquals(0, stance.arm(false, 0));
        assertEquals(-20, stance.knee(false));
        assertEquals(-15, stance.body(1));
    }

    @Test
    void wrongFilesAreRefused() {
        for (String wrong :
                List.of(
                        "{\"length\": 0, \"keys\": [{\"at\": 0}]}",
                        "{\"length\": 5, \"keys\": []}",
                        "{\"length\": 5, \"keys\": [{\"at\": 6, \"elbow_r\": 1}]}",
                        "{\"length\": 5, \"keys\": [{\"at\": 0, \"arm_r\": [1]}]}",
                        "{\"length\": 5, \"keys\": [{\"at\": 3, \"elbow_r\": 1},"
                                + " {\"at\": 2, \"elbow_r\": 1}]}")) {
            assertThrows(RuntimeException.class, () -> clip(wrong), wrong);
        }
    }
}
