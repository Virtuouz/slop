package io.github.virtuouz.slop.core.api.gear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScoreRangeTest {
    @Test
    void readsOneScoreOrARange() {
        assertEquals(Optional.of(new ScoreRange(150, 150)), ScoreRange.parse("150"));
        assertEquals(Optional.of(new ScoreRange(150, 200)), ScoreRange.parse("150-200"));
        assertEquals(Optional.of(new ScoreRange(0, 1000)), ScoreRange.parse("0-1000"));
    }

    @Test
    void refusesWhatIsNoRange() {
        for (String text : List.of("", "200-150", "150-", "-150", "1-2-3", "IV", "1001", "99999")) {
            assertEquals(Optional.empty(), ScoreRange.parse(text), text);
        }
    }

    @Test
    void filesSayAScoreOrNothing() {
        assertEquals(Optional.of(new ScoreRange(170, 265)), field("{\"score\": [170, 265]}"));
        assertEquals(Optional.empty(), field("{}"));
        for (String wrong :
                List.of(
                        "{\"score\": [265, 170]}",
                        "{\"score\": [170]}",
                        "{\"score\": [-1, 5]}",
                        "{\"score\": [1, 1001]}",
                        "{\"tiers\": [5, 4]}",
                        "{\"tiers\": [0, 4]}",
                        "{\"tiers\": [4, 6]}")) {
            assertTrue(
                    ScoreRange.FIELD
                            .codec()
                            .parse(JsonOps.INSTANCE, JsonParser.parseString(wrong))
                            .isError(),
                    wrong);
        }
    }

    @Test
    void theStepsOfOlderFilesAreStillRead() {
        assertEquals(Optional.of(ScoreRange.old(4, 5)), field("{\"tiers\": [4, 5]}"));
        assertEquals(170, ScoreRange.old(4, 5).min());
        for (int step = 1; step < 5; step++) {
            assertTrue(ScoreRange.old(step, step).min() < ScoreRange.old(step + 1, 5).min());
        }
    }

    @Test
    void bothEndsBelongToIt() {
        ScoreRange range = new ScoreRange(100, 150);
        assertTrue(range.contains(100) && range.contains(150));
        assertFalse(range.contains(99.9) || range.contains(150.1));
        assertEquals(0, range.away(120));
        assertEquals(20, range.away(80));
        assertEquals(50, range.away(200));
    }

    private static Optional<ScoreRange> field(String json) {
        return ScoreRange.FIELD
                .codec()
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .getOrThrow();
    }
}
