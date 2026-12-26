package io.github.virtuouz.slop.titles.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StayTest {
    private final Stay<String> stay = new Stay<>();

    @Test
    void onlyWhatLastsCounts() {
        assertFalse(stay.update("forest", 0, 60));
        assertFalse(stay.update("river", 40, 60));
        assertFalse(stay.update("forest", 50, 60));
        assertFalse(stay.update("forest", 109, 60));
        assertTrue(stay.update("forest", 110, 60));
        assertFalse(stay.update("forest", 111, 60));
    }

    @Test
    void aShortStepAsideIsNotAReturn() {
        stay.update("forest", 0, 60);
        assertTrue(stay.update("forest", 60, 60));
        assertFalse(stay.update("river", 70, 60));
        assertFalse(stay.update("forest", 90, 60));
        assertFalse(stay.update("forest", 200, 60));
    }

    @Test
    void leavingIsNoArrival() {
        stay.update("village", 0, 0);
        assertFalse(stay.update(null, 10, 0));
        assertTrue(stay.update("village", 20, 0));
    }
}
