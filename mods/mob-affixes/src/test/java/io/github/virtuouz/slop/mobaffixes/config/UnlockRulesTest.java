package io.github.virtuouz.slop.mobaffixes.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import org.junit.jupiter.api.Test;

class UnlockRulesTest {
    @Test
    void progressUnlocksHigherTiers() {
        UnlockRules rules = UnlockRules.DEFAULT;
        assertEquals(Tier.IRON, rules.highest(false, false));
        assertEquals(Tier.NETHERITE, rules.highest(true, false));
        assertEquals(Tier.NETHER_STAR, rules.highest(true, true));
        assertEquals(Tier.NETHER_STAR, rules.highest(false, true));
    }
}
