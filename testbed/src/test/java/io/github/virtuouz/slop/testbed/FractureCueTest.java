package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FractureCueTest {
    @Test
    void jumpsAcrossCutsWithoutCarryingTheFlash() {
        assertEquals(1f, FractureCue.at(2845).spread());
        assertEquals(1f, FractureCue.at(2841).flare());
        assertFalse(FractureCue.at(2863).enabled());
        assertFalse(FractureCue.at(2748).enabled());
        for (int i = 2749; i <= 2862; i++) {
            var cue = FractureCue.at(i);
            assertTrue(cue.enabled());
            assertEquals(i == 2758, cue.solid());
            assertEquals(i >= 2843 && i <= 2847, cue.spread() > 0);
            assertEquals(i >= 2841 && i <= 2847, cue.flare() > 0);
        }
    }
}
