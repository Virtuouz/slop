package io.github.virtuouz.slop.bosses.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkyPatternTest {
    @Test
    void isTheSameForTheSameSeed() {
        SkyPattern one = new SkyPattern(7, 96);
        SkyPattern other = new SkyPattern(7, 96);
        assertEquals(one.pieces(), other.pieces());
        assertNotEquals(one.pieces(), new SkyPattern(8, 96).pieces());
    }

    @Test
    void everyPixelOfAPieceBelongsToItAlone() {
        SkyPattern pattern = new SkyPattern(7, 224);
        for (int id = 0; id < pattern.pieces().size(); id++) {
            for (SkyPattern.Run run : pattern.pieces().get(id).fill()) {
                for (int x = run.from(); x < run.to(); x++) {
                    assertEquals(id, pattern.pieceAt(x, run.row()));
                }
            }
        }
    }

    @Test
    void breaksAHoleInTheMiddleAndLeavesTheOutside() {
        for (long seed = 0; seed < 20; seed++) {
            SkyPattern pattern = new SkyPattern(seed, 96);
            for (int y = 42; y < 54; y++) {
                for (int x = 42; x < 54; x++) {
                    int piece = pattern.pieceAt(x, y);
                    assertTrue(piece >= 0 && pattern.pieces().get(piece).falls(), "seed " + seed);
                }
            }
            for (int i = 0; i < 96; i++) {
                int piece = pattern.pieceAt(i, 2);
                assertFalse(piece >= 0 && pattern.pieces().get(piece).falls(), "seed " + seed);
            }
        }
    }

    @Test
    void breakingCracksWhatWasWhole() {
        SkyTimes times = SkyTimes.NONE.brokenAt(100);
        assertEquals(100 - SkyTimes.CRACK_TICKS, times.crack());
        assertEquals(10, SkyTimes.NONE.crackedAt(10).brokenAt(100).crack());
        assertFalse(times.over(1000));
        assertTrue(times.closedAt(200, 0).over(200 + SkyTimes.AT_ONCE_TICKS));
    }
}
