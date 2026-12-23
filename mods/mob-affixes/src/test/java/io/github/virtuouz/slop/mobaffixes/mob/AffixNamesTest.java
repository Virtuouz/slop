package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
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
                "Ancient Swift Zombie of Ruin, the Gravelord",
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
}
