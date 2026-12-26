package io.github.virtuouz.slop.bosses.client.wound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class HandClipsTest {
    @Test
    void bothPalmsTurnUpAndTheFingersKeepMoving() throws IOException {
        HandClips clips;
        try (var reader =
                new InputStreamReader(
                        getClass()
                                .getResourceAsStream(
                                        "/assets/slop_bosses/mesh/celophane_cast.json"),
                        StandardCharsets.UTF_8)) {
            clips = new Gson().fromJson(reader, HandClips.class);
        }
        for (boolean left : new boolean[] {true, false}) {
            var punch = clips.at(0, 0, 0, 28, left);
            var cast = clips.at(40, 0, 0, 28, left);
            var alone = clips.at(40, 20, 0, 28, left);
            assertTrue(cast.bend() < -40 && alone.bend() < -30);
            assertTrue(alone.reach() < cast.reach());
            for (int finger = 0; finger < 5; finger++) {
                assertNotNull(clips.tip("finger" + finger + (finger == 4 ? "1" : "2")));
                assertEquals(2, punch.curl(finger));
                assertTrue(cast.curl(finger) < 1);
                assertTrue(alone.curl(finger) > cast.curl(finger));
                double low = 2;
                double high = 0;
                for (int tick = 40; tick < 120; tick++) {
                    double curl = clips.at(tick, 0, 0, 28, left).curl(finger);
                    low = Math.min(low, curl);
                    high = Math.max(high, curl);
                }
                assertTrue(high - low > 0.1 && high - low < 0.4);
                assertEquals(cast.curl(finger), clips.at(120, 0, 0, 28, left).curl(finger));
            }
            assertEquals(0, clips.at(40, 20, 28, 28, left).reach(), 1.0E-6);
        }
    }
}
