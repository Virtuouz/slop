package io.github.virtuouz.slop.tooltips.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PlacementTest {
    @Test
    void aTooltipInsideTheWindowStays() {
        assertEquals(50, Placement.clamp(50, 100, 320));
    }

    @Test
    void theFrameStaysInsideAtBothEnds() {
        assertEquals(4, Placement.clamp(-8, 100, 320));
        assertEquals(216, Placement.clamp(300, 100, 320));
    }

    @Test
    void ornamentsNeedRoomToo() {
        assertEquals(12, Placement.clamp(0, 100, 320, 12, 20));
        assertEquals(200, Placement.clamp(300, 100, 320, 12, 20));
    }

    @Test
    void whatIsTooLargeStartsAtTheTop() {
        assertEquals(4, Placement.clamp(-200, 500, 240));
    }

    @Test
    void linesGetAShareOfTheWindowButNeverMoreThanFits() {
        assertEquals(288, Settings.DEFAULTS.wrapWidth(640));
        assertEquals(170, Settings.DEFAULTS.wrapWidth(320));
        assertEquals(152, Settings.DEFAULTS.wrapWidth(160));
    }
}
