package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HurtReactionTest {
    private final HurtReaction reaction = new HurtReaction();

    private boolean plays(int hurtTime) {
        return reaction.plays(hurtTime, true, false);
    }

    @Test
    void itOutlastsTheFlashAndThenEnds() {
        assertFalse(plays(0));
        assertTrue(plays(10));
        assertTrue(reaction.begins());
        for (int left = 9; left >= -10; left--) {
            assertTrue(plays(Math.max(left, 0)));
            assertFalse(reaction.begins());
        }
        assertFalse(reaction.plays(0, true, true));
        assertFalse(plays(0));
    }

    @Test
    void aShortOnePlaysOnceForEachHit() {
        assertTrue(plays(10));
        assertFalse(reaction.plays(4, true, true), "the flash goes on");
        assertFalse(plays(3));
    }

    @Test
    void aMoveOrAWalkTakesOver() {
        assertTrue(plays(10));
        assertFalse(reaction.plays(9, false, false));
        assertFalse(plays(8), "not again for the same hit");
    }

    @Test
    void aHitOnTheWayShowsIfItStopsInTime() {
        assertFalse(reaction.plays(10, false, false));
        assertTrue(plays(8));
        HurtReaction late = new HurtReaction();
        assertFalse(late.plays(10, false, false));
        assertFalse(late.plays(0, false, false));
        assertFalse(late.plays(0, true, false));
    }

    @Test
    void aNewHitWaitsForTheEnd() {
        assertTrue(plays(10));
        assertTrue(plays(2));
        assertTrue(plays(10));
        assertFalse(reaction.begins(), "doesn't break into it");
        assertTrue(reaction.plays(5, true, true));
        assertTrue(reaction.begins(), "still flashing at the end");
        assertTrue(plays(10));
        assertTrue(plays(0));
        assertFalse(reaction.plays(0, true, true), "the flash is long over");
    }
}
