package io.github.virtuouz.slop.tooltips.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

class WrapTest {
    // Every character is one wide, so a width is a number of characters.
    private static final Wrap.Widths ONE = (codePoint, style) -> 1;

    private static FormattedCharSequence plain(String text) {
        return FormattedCharSequence.forward(text, Style.EMPTY);
    }

    private static String text(FormattedCharSequence line) {
        StringBuilder text = new StringBuilder();
        line.accept((index, style, codePoint) -> {
            text.appendCodePoint(codePoint);
            return true;
        });
        return text.toString();
    }

    private static List<String> wrap(String text, float max) {
        return Wrap.wrap(plain(text), max, ONE, false).stream().map(WrapTest::text).toList();
    }

    @Test
    void aLineThatFitsIsLeftAsItIs() {
        FormattedCharSequence line = plain("short line");
        assertSame(line, Wrap.wrap(line, 10, ONE, false).getFirst());
    }

    @Test
    void linesBreakAtSpaces() {
        assertEquals(List.of("one two", "three", "four"), wrap("one two three four", 8));
        assertEquals(List.of("abc def", "ghi"), wrap("abc def ghi", 7));
        assertEquals(List.of("abc", "def"), wrap("abc    def", 5));
    }

    @Test
    void aWordThatIsTooLongIsCut() {
        assertEquals(List.of("abcd", "efgh", "ij"), wrap("abcdefghij", 4));
        assertEquals(List.of("a", "b"), wrap("ab", 0.5F));
        assertEquals(List.of("a", "bcde", "fg"), wrap("a bcdefg", 4));
    }

    @Test
    void theIndentRepeats() {
        assertEquals(List.of("  one two", "  three"), wrap("  one two three", 10));
        // Too deep to keep.
        assertEquals(List.of("abc", "def"), wrap("      abc def", 6));
        assertEquals(List.of(""), wrap("        ", 4));
    }

    @Test
    void stylesStayWithTheirCharacters() {
        Style red = Style.EMPTY.withColor(ChatFormatting.RED);
        Style bold = Style.EMPTY.withBold(true);
        FormattedCharSequence line =
                FormattedCharSequence.composite(
                        FormattedCharSequence.forward("red words ", red),
                        FormattedCharSequence.forward("bold words", bold));
        List<FormattedCharSequence> lines = Wrap.wrap(line, 6, ONE, false);
        assertEquals(
                List.of("red", "words", "bold", "words"),
                lines.stream().map(WrapTest::text).toList());
        List<Style> expected = List.of(red, red, bold, bold);
        for (int i = 0; i < lines.size(); i++) {
            Style style = expected.get(i);
            lines.get(i)
                    .accept((index, found, codePoint) -> {
                        assertEquals(style, found);
                        return true;
                    });
        }
    }

    @Test
    void widerCharactersCountForMore() {
        Wrap.Widths widths = (codePoint, style) -> style.isBold() ? 2 : 1;
        FormattedCharSequence line =
                FormattedCharSequence.forward("ab cd", Style.EMPTY.withBold(true));
        assertEquals(
                List.of("ab", "cd"),
                Wrap.wrap(line, 6, widths, false).stream().map(WrapTest::text).toList());
    }

    @Test
    void rightToLeftTextStartsAtItsRightEnd() {
        // In visual order "one two three" reads from the right.
        List<String> lines =
                Wrap.wrap(plain("eerht owt eno"), 8, ONE, true).stream()
                        .map(WrapTest::text)
                        .toList();
        assertEquals(List.of("owt eno", "eerht"), lines);
    }
}
