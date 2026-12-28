package io.github.virtuouz.slop.mobaffixes.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class FarmRulesTest {
    @Test
    void theChanceFallsStepByStepToNothing() {
        FarmRules rules = FarmRules.DEFAULT;
        assertEquals(1, rules.chance(0));
        assertEquals(1, rules.chance(39));
        double last = 1;
        for (int before = 40; before < 80; before++) {
            double chance = rules.chance(before);
            assertTrue(chance > 0 && chance < last, before + ": " + chance);
            last = chance;
        }
        assertEquals(0, rules.chance(80));
        assertEquals(0, rules.chance(5_000));
    }

    @Test
    void aWayToSpawnThatIsNoneIsRefused() {
        var json = JsonParser.parseString("{\"exempt_spawns\": [\"farmed\"]}");
        assertTrue(FarmRules.CODEC.parse(JsonOps.INSTANCE, json).isError());
    }
}
