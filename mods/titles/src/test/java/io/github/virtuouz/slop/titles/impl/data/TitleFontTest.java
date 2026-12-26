package io.github.virtuouz.slop.titles.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TitleFontTest {
    private static final TitleFont FONT =
            new TitleFont(
                    ResourceLocation.parse("t:font.png"),
                    100,
                    10,
                    4,
                    2,
                    2,
                    5,
                    Map.of(
                            "A", new TitleFont.Glyph(0, 10, -1, 8),
                            "V", new TitleFont.Glyph(10, 10, -1, 8),
                            "\u0301", new TitleFont.Glyph(20, 4, 0, 2)),
                    Map.of("AV", -3));

    private static List<Integer> places(String name) {
        return FONT.set(name).orElseThrow().letters().stream().map(TitleFont.Placed::x).toList();
    }

    @Test
    void somePairsStandCloser() {
        assertEquals(List.of(0, 10), places("AA"));
        assertEquals(List.of(0, 7), places("av"));
        assertEquals(15, FONT.set("AV").orElseThrow().width());
        // Not across a space.
        assertEquals(List.of(0, 15), places("A V"));
    }

    @Test
    void accentsStandOverTheirLetter() {
        assertEquals(List.of(0, 3, 7), places("\u00c1V"));
    }

    @Test
    void aNameWithAnUnknownLetterIsLeftToTheGame() {
        assertTrue(FONT.set("A\u0416").isEmpty());
        assertTrue(FONT.set("  ").isEmpty());
    }
}
