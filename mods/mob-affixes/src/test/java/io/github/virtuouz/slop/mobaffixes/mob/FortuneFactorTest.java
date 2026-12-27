package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class FortuneFactorTest {
    /** The dice as they were before anything but the biome could change them. */
    private static Tier before(AffixConfig config, RandomSource random, double factor) {
        double range = factor == 1 ? 100 : Math.max(100 / factor, config.tiers().totalChance());
        double roll = random.nextDouble() * range;
        for (Tier tier : Tier.values()) {
            roll -= config.tiers().chance(tier);
            if (roll < 0) {
                return tier;
            }
        }
        return Tier.NONE;
    }

    @Test
    void withoutAnybodyAskingEveryMobIsAsBefore() {
        for (double factor : new double[] {1, 0.5, 2, 10}) {
            RandomSource then = RandomSource.create(490);
            RandomSource now = RandomSource.create(490);
            AffixRoller roller = new AffixRoller(AffixConfig.DEFAULT, now);
            for (int i = 0; i < 50_000; i++) {
                assertEquals(
                        before(AffixConfig.DEFAULT, then, factor),
                        roller.rollTier(Tier.NETHER_STAR, factor));
            }
            assertEquals(then.nextLong(), now.nextLong());
        }
    }

    /** Twice as many Gold mobs and no Leather ones stay that, whoever is near. */
    @Test
    void aServersOwnChancesKeepTheirProportions() {
        AffixConfig config =
                AffixConfig.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        "{\"tiers\": {\"leather\": {\"chance\": 0},"
                                                + " \"gold\": {\"chance\": 16}}}"))
                        .getOrThrow();
        AffixRoller roller = new AffixRoller(config, RandomSource.create(490));
        Map<Tier, Integer> counts = new EnumMap<>(Tier.class);
        int n = 200_000;
        for (int i = 0; i < n; i++) {
            Tier tier =
                    roller.rollTier(Tier.NETHER_STAR, 1, each -> each == Tier.IRON ? 10 : 1.5);
            assertNotEquals(Tier.LEATHER, tier);
            counts.merge(tier, 1, Integer::sum);
        }
        assertEquals(24, 100.0 * counts.get(Tier.GOLD) / n, 0.5);
        assertEquals(30, 100.0 * counts.get(Tier.IRON) / n, 0.5);
    }
}
