package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest.InvalidRequestException;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class AffixRequestTest {
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");

    private static AffixRequest parse(String words) throws InvalidRequestException {
        return AffixRequest.parse(ZOMBIE, words);
    }

    @Test
    void infersTheTier() throws InvalidRequestException {
        assertEquals(Tier.LEATHER, parse("swift").tier());
        assertEquals(Tier.GOLD, parse("swift molten").tier());
        assertEquals(Tier.IRON, parse("swift molten blinking").tier());
        assertEquals(Tier.DIAMOND, parse("swift molten blinking horde").tier());
        assertEquals(Tier.NETHERITE, parse("ancient gravelord swift").tier());
        assertEquals(Tier.NETHER_STAR, parse("ancient undying swift molten leech").tier());
    }

    @Test
    void tierCanBeGiven() throws InvalidRequestException {
        assertEquals(Tier.DIAMOND, parse("swift diamond").tier());
        assertEquals(List.of(Keywords.SWIFT), parse("diamond  swift ").keywords());
        assertTrue(parse("iron").keywords().isEmpty());
    }

    @Test
    void rejectsWhatCannotWork() {
        for (String words :
                List.of(
                        "",
                        "nonsense",
                        "swift swift",
                        "hexed",
                        "ancient",
                        "ancient infernal gravelord",
                        "ancient undying regenerating",
                        "gold iron swift",
                        "swift molten leech storm ruin")) {
            assertThrows(InvalidRequestException.class, () -> parse(words), words);
        }
    }

    @Test
    void suggestsOnlyWhatStillFits() {
        List<String> next = AffixRequest.suggestions(ZOMBIE, "ancient swift gold ").toList();
        assertTrue(next.contains("horde") && next.contains("gravelord"));
        for (String wrong : List.of("swift", "infernal", "hexed", "iron")) {
            assertFalse(next.contains(wrong), wrong);
        }
    }
}
