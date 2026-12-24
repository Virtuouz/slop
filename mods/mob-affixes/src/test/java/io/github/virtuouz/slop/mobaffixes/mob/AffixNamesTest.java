package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class AffixNamesTest {
    private static String name(Tier tier, Keyword... keywords) {
        MobAffixes affixes = new MobAffixes(tier, List.of(keywords), Optional.empty(), false);
        return AffixNames.build(Component.literal("Zombie"), affixes).getString();
    }

    @Test
    void joinsNaturally() {
        assertEquals("Swift Zombie", name(Tier.LEATHER, Keywords.SWIFT));
        assertEquals(
                "Swift Molten Zombie of Blinking and Fortune",
                name(
                        Tier.DIAMOND,
                        Keywords.BLINKING,
                        Keywords.SWIFT,
                        Keywords.FORTUNE,
                        Keywords.MOLTEN));
        assertEquals(
                "Zombie of the Leech, the Storm and Ruin",
                name(Tier.IRON, Keywords.LEECH, Keywords.STORM, Keywords.RUIN));
        assertEquals(
                "Ancient Swift Zombie of Ruin, the Charnel Titan",
                name(
                        Tier.NETHERITE,
                        Keywords.SWIFT,
                        Keywords.RUIN,
                        Keywords.GRAVELORD,
                        Keywords.ANCIENT));
    }

    @Test
    void onlyKeywordsAreColored() {
        MobAffixes affixes =
                new MobAffixes(Tier.GOLD, List.of(Keywords.SWIFT), Optional.empty(), false);
        List<Component> parts =
                AffixNames.build(Component.literal("Zombie"), affixes).getSiblings();
        assertEquals(Tier.GOLD.color().getName(), parts.get(0).getStyle().getColor().serialize());
        assertEquals("Zombie", parts.get(2).getString());
        assertEquals(null, parts.get(2).getStyle().getColor());
    }

    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");

    private static String named(String mob, Tier tier, boolean forms, Keyword... keywords) {
        MobAffixes affixes = new MobAffixes(tier, List.of(keywords), Optional.empty(), false);
        Component base =
                AffixNames.baseName(
                        ResourceLocation.withDefaultNamespace(mob),
                        Component.literal("Mob"),
                        affixes,
                        forms);
        return AffixNames.build(base, affixes).getString();
    }

    @Test
    void mobsWithABossVariantAreCalledByTheirForm() {
        Map<String, List<String>> forms =
                Map.of(
                        "creeper",
                        List.of(
                                "Charred Creeper",
                                "Hollow Creeper",
                                "Cinder Husk",
                                "Furnace Abomination"),
                        "zombie",
                        List.of(
                                "Barrow Zombie",
                                "Gravebound Zombie",
                                "Rustbound Corpse",
                                "Corpse Goliath"),
                        "skeleton",
                        List.of(
                                "Skeleton Apprentice",
                                "Fevered Scholar",
                                "Runebound Adept",
                                "Fleshless Magus"),
                        "spider",
                        List.of("Pallid Spider", "Masked Spider", "Silk Stalker", "Brood Horror"),
                        "enderman",
                        List.of(
                                "Shrouded Enderman",
                                "Watching Enderman",
                                "Riftwalker",
                                "Faceless Omen"),
                        "witch",
                        List.of("Horned Witch", "Withered Witch", "Charm Hag", "Rotwood Horror"),
                        "evoker",
                        List.of(
                                "Chained Evoker",
                                "Bloodmarked Evoker",
                                "Silent Zealot",
                                "Flesh Hierophant"));
        Tier[] tiers = {Tier.LEATHER, Tier.GOLD, Tier.IRON, Tier.DIAMOND};
        forms.forEach((mob, names) -> {
            for (int i = 0; i < tiers.length; i++) {
                assertEquals(names.get(i), named(mob, tiers[i], true));
            }
            for (Tier tier : List.of(Tier.NONE, Tier.NETHERITE, Tier.NETHER_STAR)) {
                assertEquals("Mob", named(mob, tier, true));
            }
        });
        assertEquals("Mob", named("husk", Tier.IRON, true));
        assertEquals(
                "Swift Rustbound Corpse of Blinking",
                named("zombie", Tier.IRON, true, Keywords.SWIFT, Keywords.BLINKING));
        assertEquals("Swift Mob", named("zombie", Tier.LEATHER, false, Keywords.SWIFT));
    }

    @Test
    void aNameTagBeatsTheForm() {
        MobAffixes affixes =
                new MobAffixes(
                        Tier.DIAMOND, List.of(), Optional.of(Component.literal("Bob")), false);
        assertEquals(
                "Bob",
                AffixNames.baseName(ZOMBIE, Component.literal("Zombie"), affixes, true)
                        .getString());
    }

    @Test
    void bossTitlesDependOnTheTier() {
        List<List<Object>> titles =
                List.of(
                        List.of(
                                Keywords.WALKING_CATACLYSM,
                                "the Bloodfire Behemoth",
                                "the World-Ender"),
                        List.of(Keywords.GRAVELORD, "the Charnel Titan", "the Grave of Nations"),
                        List.of(
                                Keywords.BONE_SOVEREIGN,
                                "the Marrow King",
                                "the Ossuary Leviathan"),
                        List.of(
                                Keywords.SILK_TYRANT,
                                "the Crimson Matriarch",
                                "the Thousandfold Maw"),
                        List.of(Keywords.VOID_HERALD, "the Rift Colossus", "the Star-Eater"),
                        List.of(Keywords.HEXMOTHER, "the Blight Matron", "the Mother of Plagues"),
                        List.of(Keywords.ARCHSUMMONER, "the Crimson Pontiff", "the Sleeping God"));
        for (List<Object> title : titles) {
            Keyword keyword = (Keyword) title.get(0);
            assertEquals("Mob, " + title.get(1), name("Mob", Tier.NETHERITE, keyword));
            assertEquals("Mob, " + title.get(2), name("Mob", Tier.NETHER_STAR, keyword));
        }
    }

    private static String name(String mob, Tier tier, Keyword keyword) {
        MobAffixes affixes = new MobAffixes(tier, List.of(keyword), Optional.empty(), false);
        return AffixNames.build(Component.literal(mob), affixes).getString();
    }
}
