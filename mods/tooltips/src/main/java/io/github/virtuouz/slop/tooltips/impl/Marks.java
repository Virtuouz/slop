package io.github.virtuouz.slop.tooltips.impl;

import net.minecraft.util.FormattedCharSequence;

/**
 * How a detail line is recognised when it is drawn. The mark is the style's insertion text, which
 * survives wrapping and reordering and means nothing in a tooltip.
 */
public final class Marks {
    public static final String DETAILS = "slop_tooltips:details";

    /** A character that vanilla's font draws with no width. */
    public static final String BLANK = "\u200c";

    private Marks() {}

    public static boolean isDetail(FormattedCharSequence line) {
        GroupedLine grouped = GroupedLine.of(line);
        if (grouped != null) {
            return grouped.detail();
        }
        // The visit stops, and returns false, at the first marked character.
        return !line.accept((index, style, codePoint) -> !DETAILS.equals(style.getInsertion()));
    }
}
