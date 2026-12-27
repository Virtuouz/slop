package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class EliteFactorTest {
    @Test
    void aFullTableStillHasTheSameProportionsAndUnlocks() {
        AffixRoller roller = new AffixRoller(AffixConfig.DEFAULT, RandomSource.create(388));
        assertEquals(Tier.NONE, roller.rollTier(Tier.NETHER_STAR, 0));
        int n = 100_000;
        int leather = 0;
        for (int i = 0; i < n; i++) {
            Tier tier = roller.rollTier(Tier.IRON, 10);
            assertNotEquals(Tier.NONE, tier);
            assertTrue(tier.compareTo(Tier.IRON) <= 0);
            if (tier == Tier.LEATHER) {
                leather++;
            }
        }
        double p = 16.0 / 28;
        assertEquals(n * p, leather, 5 * Math.sqrt(n * p * (1 - p)));
    }
}
