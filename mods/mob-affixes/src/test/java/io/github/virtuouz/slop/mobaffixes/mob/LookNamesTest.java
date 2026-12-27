package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LookNamesTest {
    @Test
    void onlyTieredMobsOfTheSevenKindsHaveALook() {
        assertEquals(
                Optional.of("creeper_nether_star"),
                LookNames.of("minecraft:creeper", Tier.NETHER_STAR));
        assertEquals(Optional.of("zombie_leather"), LookNames.of("minecraft:zombie", Tier.LEATHER));
        assertEquals(Optional.empty(), LookNames.of("minecraft:zombie", Tier.NONE));
        assertEquals(Optional.empty(), LookNames.of("minecraft:cave_spider", Tier.DIAMOND));
        assertEquals(Optional.empty(), LookNames.of("minecraft:husk", Tier.GOLD));
    }

    @Test
    void namesSplitIntoMobAndTier() {
        assertEquals("witch", LookNames.mob("witch_nether_star"));
        assertEquals(Tier.NETHER_STAR, LookNames.tier("witch_nether_star"));
        assertEquals("hexmother", LookNames.bossModel("witch_gold"));
    }

    // A giant whose walk went by the speed of the smallest look slid over the ground.
    @Test
    void aHigherLookHasTheLastWord() {
        Map<String, Map<String, Double>> speeds =
                Map.of(
                        "enderman_leather", Map.of("walk", 3.875, "run", 8.75),
                        "enderman_netherite", Map.of("walk", 4.5));
        assertEquals(
                Map.of("walk", 4.5, "run", 8.75),
                LookNames.merged("enderman_nether_star", speeds::get));
        assertEquals(3.875, LookNames.merged("enderman_gold", speeds::get).get("walk"));
    }

    @Test
    void aMissingLookFallsBackToTheNextLowerOne() {
        assertEquals(
                List.of("evoker_iron", "evoker_gold", "evoker_leather"),
                LookNames.chain("evoker_iron"));
        Set<String> made = Set.of("zombie_leather", "zombie_iron");
        assertEquals(
                Optional.of("zombie_iron"),
                LookNames.resolve("zombie_nether_star", made::contains));
        assertEquals(
                Optional.of("zombie_leather"), LookNames.resolve("zombie_gold", made::contains));
        assertEquals(Optional.empty(), LookNames.resolve("skeleton_diamond", made::contains));
    }
}
