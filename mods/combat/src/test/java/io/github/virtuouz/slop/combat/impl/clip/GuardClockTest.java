package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import org.junit.jupiter.api.Test;

class GuardClockTest {
    private final GuardClock clock = new GuardClock();
    private static final Map<String, Integer> LENGTH =
            Map.of(
                    "raise",
                    5,
                    "hold",
                    12,
                    "release",
                    5,
                    "broken",
                    20,
                    "recoil_light",
                    5,
                    "recoil_heavy",
                    10,
                    "perfect",
                    6);

    private GuardClock.Frame at(long now) {
        return clock.at(now, 0, key -> LENGTH.getOrDefault(key, 0));
    }

    @Test
    void snapsLoopsAndLowers() {
        assertNull(at(5));
        clock.tick(true, 6, 0, false);
        assertEquals(0, at(6).weight());
        assertEquals(1, at(7).weight());
        assertEquals("raise", at(10).slot());
        assertEquals("hold", at(11).slot());
        assertEquals(at(11), at(23));
        clock.hit("recoil_light", 24);
        assertEquals("recoil_light", at(28).slot());
        assertEquals("hold", at(29).slot());
        assertEquals(6, at(29).tick());
        clock.hit("recoil_heavy", 30);
        assertEquals("recoil_heavy", at(39).slot());
        clock.tick(false, 40, 0, false);
        assertEquals("release", at(40).slot());
        assertEquals(.5, at(44).weight());
        assertNull(at(45));
    }

    @Test
    void impactsOutliveCoverAndNeverReplayOnTheNextRaise() {
        for (String slot : new String[] {"broken", "perfect"}) {
            clock.tick(true, 10, 0, false);
            clock.hit(slot, 12);
            clock.tick(false, 13, 0, false);
            assertEquals(slot, at(14).slot());
            assertNull(at(12 + LENGTH.get(slot)));
            clock.tick(true, 36, 0, false);
            assertEquals("raise", at(36).slot());
            clock.tick(false, 39, 0, false);
        }
    }

    @Test
    void walksAtTheDrawnPaceAndKeepsTheUpperClock() {
        for (boolean shield : new boolean[] {false, true}) {
            GuardClock walking = new GuardClock();
            for (int tick = 1; tick <= 8; tick++)
                walking.tick(true, tick, shield ? .043 : .108, shield);
            var frame = walking.at(8, .5F, LENGTH::get);
            assertEquals(7.5, frame.phase());
            assertEquals(2.5, frame.tick());
            assertEquals(1, frame.walking());
            walking.hit("recoil_heavy", 9);
            assertEquals(0, walking.at(10, 0, LENGTH::get).walking());
            assertNull(new GuardClock().at(10, 0, k -> 0));
        }
    }
}
