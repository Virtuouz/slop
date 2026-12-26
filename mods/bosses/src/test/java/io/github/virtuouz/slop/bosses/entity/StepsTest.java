package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class StepsTest {
    private static final Steps STEPS =
            Steps.parse(
                    JsonParser.parseString(
                                    """
                                    {"holds": [3, 1, 2], "clips": {
                                      "blow": {"ticks": 10, "frames": [[0, 0.1], [4, 0.5]]},
                                      "round": {"ticks": 12, "loop": true},
                                      "poses": {"ticks": 5, "loop": true, "frames": [[0, 2], [3, 1]]}
                                    }}\
                                    """)
                            .getAsJsonObject());

    @Test
    void aPoseIsHeldAndThenTheNextIsThereAtOnce() {
        assertEquals(0.1, STEPS.second("blow", 0));
        assertEquals(0.1, STEPS.second("blow", 3));
        assertEquals(0.5, STEPS.second("blow", 4));
        assertEquals(0.5, STEPS.second("blow", 400));
    }

    @Test
    void theHoldsAreUneven() {
        long[] cuts = {0, 0, 0, 3, 4, 4, 6, 6, 6, 9, 10, 10, 12};
        for (int tick = 0; tick < cuts.length; tick++) {
            assertEquals(cuts[tick], STEPS.cut(tick), "tick " + tick);
        }
    }

    @Test
    void oneThatRepeatsGoesByTheClock() {
        assertEquals(0.2, STEPS.second("round", 12 * 1000 + 5));
        assertEquals(2, STEPS.second("poses", 5 * 1000 + 2));
        assertEquals(1, STEPS.second("poses", 5 * 1000 + 3));
    }

    @Test
    void onlyWhoHasAFileMovesLikeThat() {
        assertNull(Steps.of("morwenna"));
        assertNotNull(Steps.of("morwenna_beast"));
    }

    /** The longest she stands still is a second, so that she never looks stuck. */
    @Test
    void theBeastNeverStandsStillForLong() {
        Steps steps = Steps.of("morwenna_beast");
        steps.clips()
                .forEach((name, clip) -> {
                    int before = 0;
                    for (Steps.Frame frame : clip.frames()) {
                        assertTrue(frame.tick() - before <= 20, name + frame);
                        before = frame.tick();
                    }
                });
    }
}
