package io.github.virtuouz.slop.bosses.client.wound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** One sees by the uppercut's hand whether it can hurt, hangs there open, or is about to go. */
class WoundPoseTest {
    private static final int STAYS = 140;

    private static WoundLook look() throws IOException {
        try (var in =
                new InputStreamReader(
                        WoundPoseTest.class.getResourceAsStream(
                                "/data/slop_bosses/slop_wound/uppercut.json"),
                        StandardCharsets.UTF_8)) {
            return WoundLook.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(in)).getOrThrow();
        }
    }

    private static WoundPose at(double since, double worn) throws IOException {
        WoundLook look = look();
        int warn = look.warnTicks();
        return WoundPose.at(look, STAYS, warn + since, warn + STAYS, worn);
    }

    @Test
    void itStrikesAsAFistAndThenHangsThereOpen() throws IOException {
        assertTrue(at(-6, 0).reach() < 0.1, "out of the ground before it strikes");
        assertEquals(1, at(0, 0).reach(), 0.03);
        assertEquals(2, at(0, 0).curl(), 0.01);
        assertEquals(1, at(0, 0).power(), 0.01);
        for (double since = 30; since < STAYS - WoundLook.WAKE_TICKS; since++) {
            for (double worn : new double[] {0, 1}) {
                WoundPose open = at(since, worn);
                assertTrue(open.curl() < 1.3, "a fist after " + since);
                assertTrue(open.bend() > 40, "upright after " + since);
                assertEquals(0, open.power(), 0.01);
            }
        }
    }

    @Test
    void itWakesBeforeItGoes() throws IOException {
        WoundPose last = at(STAYS, 0);
        assertTrue(last.curl() > 1.9 && last.power() > 0.45, "limp to the end: " + last);
    }

    /** No jump between two ticks but for the blow, also as it lets go after many hits. */
    @Test
    void nothingJumps() throws IOException {
        for (double worn : new double[] {0, 0.5, 1}) {
            for (double since = 1; since < STAYS + 30; since += 0.5) {
                WoundPose one = at(since, worn);
                WoundPose two = at(since + 0.5, worn);
                String when = " after " + since + ", worn " + worn;
                assertEquals(one.bend(), two.bend(), 9, "bend" + when);
                assertEquals(one.raise(), two.raise(), 3, "raise" + when);
                assertEquals(one.curl(), two.curl(), 0.25, "curl" + when);
                assertEquals(one.reach(), two.reach(), 0.11, "reach" + when);
            }
        }
    }

    @Test
    void oneThatIsHurriedIsGoneSooner() throws IOException {
        WoundLook look = look();
        WoundLook hurried = look.hurried(2.5);
        assertEquals(look.warnTicks(), hurried.warnTicks());
        int letsGo = look.warnTicks() + STAYS;
        int gone = letsGo + hurried.backTicks();
        assertEquals(0, WoundPose.at(hurried, STAYS, gone, letsGo, 1).reach(), 0.01);
        assertTrue(WoundPose.at(look, STAYS, gone, letsGo, 1).reach() > 0.5);
    }
}
