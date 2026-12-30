package io.github.virtuouz.slop.testbed.stress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class FakeClientTest {
    private final Map<String, Long> counts = new HashMap<>();
    private final FakeClient.Outcomes outcomes = new FakeClient.Outcomes(counts);

    @Test
    void onlyFreshOwnerRunsStartAnAttack() {
        outcomes.start(1, 2, false, 10, "sword");
        outcomes.start(1, 1, true, 10, "sword");
        assertTrue(counts.isEmpty());
        outcomes.start(1, 1, false, 1, "sword");
        outcomes.start(1, 1, false, 1, "sword");
        outcomes.start(1, 1, false, 2, "sword");
        assertEquals(Map.of("command graph started sword", 2L), counts);
    }

    @Test
    void resettingTheWindowDoesNotCountAnOldActionAgain() {
        outcomes.start(1, 1, false, 7, "sword");
        counts.clear();
        outcomes.start(1, 1, false, 7, "sword");
        assertTrue(counts.isEmpty());
        outcomes.start(1, 1, false, 8, "sword");
        assertEquals(Map.of("command graph started sword", 1L), counts);
    }

    @Test
    void twoPlayersCanStartTheSameAction() {
        var second = new FakeClient.Outcomes(counts);
        outcomes.start(1, 1, false, 1, "sword");
        second.start(2, 2, false, 1, "sword");
        assertEquals(Map.of("command graph started sword", 2L), counts);
    }
}
