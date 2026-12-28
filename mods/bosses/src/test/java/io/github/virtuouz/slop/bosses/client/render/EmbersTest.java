package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EmbersTest {
    @Test
    void theGlowStaysDullAndNeverStandsStill() {
        for (float x = -1; x <= 1; x += 0.25F) {
            for (float y = 0; y <= 6; y += 0.25F) {
                float least = 1, most = 0;
                for (int tick = 0; tick < 2000; tick++) {
                    float now = Embers.light(x, y, tick);
                    float next = Embers.light(x, y, tick + 1);
                    assertTrue(now >= 0 && now <= Embers.MOST);
                    assertTrue(Math.abs(next - now) < 0.03F, "it flickers");
                    least = Math.min(least, now);
                    most = Math.max(most, now);
                }
                assertTrue(least == 0 && most > Embers.MOST / 2, "a still ember at " + x + " " + y);
            }
        }
    }
}
