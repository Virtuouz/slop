package io.github.virtuouz.slop.core.api.gear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.core.api.gear.score.TierRange;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TierRangeTest {
    @Test
    void readsOneTierOrARange() {
        assertEquals(Optional.of(new TierRange(4, 4)), TierRange.parse("4"));
        assertEquals(Optional.of(new TierRange(4, 5)), TierRange.parse("4-5"));
        assertEquals(Optional.of(new TierRange(1, 5)), TierRange.parse("1-5"));
    }

    @Test
    void refusesWhatIsNoRange() {
        for (String text : List.of("", "0", "6", "5-4", "4-", "-4", "4-5-5", "IV", "04")) {
            assertEquals(Optional.empty(), TierRange.parse(text), text);
        }
    }
}
