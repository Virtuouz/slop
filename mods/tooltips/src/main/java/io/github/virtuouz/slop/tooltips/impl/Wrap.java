package io.github.virtuouz.slop.tooltips.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Breaks an already styled line into shorter ones. It works on characters that each keep their own
 * style, so colors and formatting carry over.
 */
public final class Wrap {
    /** How wide one character is. */
    @FunctionalInterface
    public interface Widths {
        float of(int codePoint, Style style);
    }

    private record Glyph(int codePoint, Style style) {
        boolean space() {
            return codePoint == ' ';
        }
    }

    private Wrap() {}

    /**
     * Returns the line itself if it fits. Otherwise it breaks at spaces, or inside a word that is
     * too long by itself, and further lines start with the same spaces as the first.
     *
     * @param rightToLeft whether the line is in visual order of a right to left language, so that
     *     its text starts at the right end
     */
    public static List<FormattedCharSequence> wrap(
            FormattedCharSequence line, float max, Widths widths, boolean rightToLeft) {
        List<Glyph> glyphs = new ArrayList<>();
        line.accept((index, style, codePoint) -> glyphs.add(new Glyph(codePoint, style)));
        if (width(glyphs, widths) <= max) {
            return List.of(line);
        }
        if (rightToLeft) {
            Collections.reverse(glyphs);
        }
        int indent = 0;
        while (indent < glyphs.size() && glyphs.get(indent).space()) {
            indent++;
        }
        List<Glyph> lead = glyphs.subList(0, indent);
        float leadWidth = width(lead, widths);
        // A very deep indent would leave no room for the text.
        if (leadWidth > max / 2) {
            lead = List.of();
            leadWidth = 0;
        }

        List<FormattedCharSequence> lines = new ArrayList<>();
        int start = indent;
        while (start < glyphs.size()) {
            float used = leadWidth;
            int end = start;
            int space = -1;
            while (end < glyphs.size()) {
                Glyph glyph = glyphs.get(end);
                used += widths.of(glyph.codePoint(), glyph.style());
                if (used > max && end > start) {
                    break;
                }
                if (glyph.space()) {
                    space = end;
                }
                end++;
            }
            int next = end;
            if (end < glyphs.size()) {
                if (glyphs.get(end).space()) {
                    next = end;
                } else if (space > start) {
                    end = space;
                    next = space;
                }
                while (next < glyphs.size() && glyphs.get(next).space()) {
                    next++;
                }
            }
            while (end > start && glyphs.get(end - 1).space()) {
                end--;
            }
            List<Glyph> part = new ArrayList<>(lead);
            part.addAll(glyphs.subList(start, end));
            if (rightToLeft) {
                Collections.reverse(part);
            }
            lines.add(sequence(part));
            start = next;
        }
        // Only spaces: nothing to show, but the line stays.
        return lines.isEmpty() ? List.of(FormattedCharSequence.EMPTY) : lines;
    }

    private static float width(List<Glyph> glyphs, Widths widths) {
        float sum = 0;
        for (Glyph glyph : glyphs) {
            sum += widths.of(glyph.codePoint(), glyph.style());
        }
        return sum;
    }

    private static FormattedCharSequence sequence(List<Glyph> glyphs) {
        return sink -> {
            int index = 0;
            for (Glyph glyph : glyphs) {
                if (!sink.accept(index, glyph.style(), glyph.codePoint())) {
                    return false;
                }
                index += Character.charCount(glyph.codePoint());
            }
            return true;
        };
    }
}
