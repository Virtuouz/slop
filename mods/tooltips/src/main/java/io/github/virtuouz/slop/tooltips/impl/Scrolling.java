package io.github.virtuouz.slop.tooltips.impl;

import java.util.List;

/**
 * Which part of a tooltip that is too tall is shown. The first line, the name, always is. Below it
 * a window of whole lines moves over the rest, so a bundle's or map's picture is never cut.
 */
public final class Scrolling {
    /**
     * @param first index of the first line shown below the name
     * @param end index after the last one
     * @param offset how far it is scrolled, within its limits
     */
    public record View(int first, int end, int offset) {}

    private Scrolling() {}

    /**
     * @param heights of all lines, the name first. There is at least one more.
     * @param available height for the name and the lines below it
     * @param offset how many lines the player has scrolled down
     */
    public static View view(List<Integer> heights, int available, int offset) {
        int room = available - heights.getFirst();
        // Scrolling ends where the last line becomes visible.
        int last = heights.size() - 1;
        int used = heights.get(last);
        while (last > 1 && used + heights.get(last - 1) <= room) {
            used += heights.get(--last);
        }
        int shownOffset = Math.clamp(offset, 0, last - 1);
        int first = 1 + shownOffset;
        // A line that is taller than the room is still shown, alone.
        int end = first + 1;
        used = heights.get(first);
        while (end < heights.size() && used + heights.get(end) <= room) {
            used += heights.get(end++);
        }
        return new View(first, end, shownOffset);
    }
}
