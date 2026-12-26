package io.github.virtuouz.slop.titles.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class StackTest {
    private static final Stack.Block BIG = new Stack.Block(300, 37, false);

    @Test
    void oneBarHasItsFullSize() {
        assertEquals(List.of(new Stack.Place(3, 3)), Stack.fit(List.of(BIG), 3, 86, 427, 3, 3));
    }

    @Test
    void theLowerOnesGiveWayFirst() {
        List<Stack.Place> places = Stack.fit(List.of(BIG, BIG, BIG), 3, 90, 427, 3, 3);
        assertEquals(3, places.get(0).pixels());
        assertTrue(places.get(2).pixels() < 3);
        Stack.Place last = places.get(2);
        assertTrue(last.y() + 37 * last.pixels() / 3.0 <= 3 + 90);
    }

    @Test
    void aNarrowWindowMakesThemSmaller() {
        assertEquals(1, Stack.fit(List.of(BIG), 3, 86, 160, 2, 2).getFirst().pixels());
    }

    @Test
    void manyAreNeverLost() {
        List<Stack.Place> places = Stack.fit(Collections.nCopies(12, BIG), 3, 86, 427, 2, 2);
        assertEquals(12, places.size());
        assertTrue(places.getLast().y() < 3 + 86);
    }
}
