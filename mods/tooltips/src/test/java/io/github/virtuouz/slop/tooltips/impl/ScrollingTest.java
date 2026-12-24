package io.github.virtuouz.slop.tooltips.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScrollingTest {
    // A name and ten lines, each 10 high.
    private static final List<Integer> LINES = Collections.nCopies(11, 10);

    @Test
    void theNameStaysAndTheRestMoves() {
        assertEquals(new Scrolling.View(1, 5, 0), Scrolling.view(LINES, 50, 0));
        assertEquals(new Scrolling.View(4, 8, 3), Scrolling.view(LINES, 50, 3));
    }

    @Test
    void scrollingStopsAtBothEnds() {
        assertEquals(new Scrolling.View(1, 5, 0), Scrolling.view(LINES, 50, -2));
        assertEquals(new Scrolling.View(7, 11, 6), Scrolling.view(LINES, 50, 99));
    }

    @Test
    void aPictureIsNeverCut() {
        List<Integer> heights = List.of(10, 10, 62, 10, 10);
        assertEquals(new Scrolling.View(1, 2, 0), Scrolling.view(heights, 60, 0));
        // Taller than the room, so it is alone.
        assertEquals(new Scrolling.View(2, 3, 1), Scrolling.view(heights, 60, 1));
        assertEquals(new Scrolling.View(3, 5, 2), Scrolling.view(heights, 60, 9));
    }
}
