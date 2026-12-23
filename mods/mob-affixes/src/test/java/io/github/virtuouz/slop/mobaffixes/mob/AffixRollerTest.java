package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Kind;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Trait;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class AffixRollerTest {
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");
    private static final ResourceLocation HUSK = ResourceLocation.withDefaultNamespace("husk");
    private static final List<ResourceLocation> MOBS =
            List.of(
                    ZOMBIE,
                    HUSK,
                    ResourceLocation.withDefaultNamespace("creeper"),
                    ResourceLocation.withDefaultNamespace("enderman"),
                    ResourceLocation.withDefaultNamespace("shulker"),
                    ResourceLocation.withDefaultNamespace("evoker"),
                    ResourceLocation.fromNamespaceAndPath("othermod", "zombie"));

    private final AffixRoller roller =
            new AffixRoller(AffixConfig.DEFAULT, RandomSource.create(20261223));

    @Test
    void tierChancesMatchTheSpec() {
        int rolls = 100_000;
        Map<Tier, Integer> counts = new EnumMap<>(Tier.class);
        for (int i = 0; i < rolls; i++) {
            counts.merge(roller.rollTier(Tier.NETHER_STAR), 1, Integer::sum);
        }
        Map<Tier, Double> percent =
                Map.of(
                        Tier.NONE, 69.95,
                        Tier.LEATHER, 20.0,
                        Tier.GOLD, 8.5,
                        Tier.IRON, 1.4,
                        Tier.DIAMOND, 0.1,
                        Tier.NETHERITE, 0.045,
                        Tier.NETHER_STAR, 0.005);
        percent.forEach((tier, chance) -> {
            double expected = rolls * chance / 100;
            double spread = Math.sqrt(expected * (1 - chance / 100));
            assertEquals(expected, counts.getOrDefault(tier, 0), 5 * spread, tier.toString());
        });
    }

    @Test
    void lockedTiersBecomeTheHighestUnlocked() {
        for (int i = 0; i < 100_000; i++) {
            assertTrue(roller.rollTier(Tier.IRON).compareTo(Tier.IRON) <= 0);
        }
    }

    @Test
    void everyRollFollowsTheRules() {
        for (ResourceLocation mob : MOBS) {
            for (Tier tier : Tier.values()) {
                for (int i = 0; i < 2_000; i++) {
                    check(mob, tier, false, roller.rollKeywords(tier, mob, false));
                    if (!tier.isMiniboss()) {
                        check(mob, tier, true, roller.rollKeywords(tier, mob, true));
                    }
                }
            }
        }
    }

    private static void check(
            ResourceLocation mob, Tier tier, boolean summoned, List<Keyword> keywords) {
        String what = tier + " " + mob + " " + keywords.stream().map(Keyword::id).toList();
        long normal = keywords.stream().filter(k -> !k.kind().isMiniboss()).count();
        switch (tier) {
            case NONE -> assertEquals(0, normal, what);
            case LEATHER -> assertEquals(1, normal, what);
            case GOLD -> assertEquals(2, normal, what);
            case IRON, NETHER_STAR -> assertEquals(3, normal, what);
            case DIAMOND -> assertEquals(4, normal, what);
            case NETHERITE -> assertTrue(normal <= 2, what);
        }
        int each = tier.isMiniboss() ? 1 : 0;
        assertEquals(each, count(keywords, Kind.MINIBOSS_PREFIX), what);
        assertEquals(each, count(keywords, Kind.MINIBOSS_ENDING), what);
        assertEquals(keywords.size(), new HashSet<>(keywords).size(), what);
        assertTrue(keywords.stream().allMatch(k -> k.worksOn(mob)), what);
        assertFalse(
                keywords.contains(Keywords.REGENERATING) && keywords.contains(Keywords.UNDYING),
                what);
        if (summoned) {
            assertTrue(
                    keywords.stream().noneMatch(k -> k.has(Trait.SUMMONS) || k.has(Trait.ON_DEATH)),
                    what);
        }
    }

    private static long count(List<Keyword> keywords, Kind kind) {
        return keywords.stream().filter(k -> k.kind() == kind).count();
    }

    @Test
    void titleReplacesTheMinibossSuffix() {
        for (int i = 0; i < 200; i++) {
            assertTrue(
                    roller.rollKeywords(Tier.NETHERITE, ZOMBIE, false)
                            .contains(Keywords.GRAVELORD));
        }
    }

    @Test
    void specificListIsUsedThirtyPercentOfTheTime() {
        int specific = 0;
        int rolls = 20_000;
        for (int i = 0; i < rolls; i++) {
            if (roller.rollKeywords(Tier.LEATHER, ZOMBIE, false).getFirst().isSpecific()) {
                specific++;
            }
        }
        assertEquals(0.3, (double) specific / rolls, 0.02);
    }
}
