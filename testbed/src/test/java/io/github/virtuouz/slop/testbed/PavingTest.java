package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PavingTest {
    @Test
    void seekThroughImpact() {
        Paving patch = new Paving(1024);
        var crest = patch.stones(8.0 / 3, false);
        assertTrue(crest.stream().anyMatch(s -> s.y() > .2 && s.tilt() > .05));
        assertEquals(
                crest, patch.stones(8.0 / 3, true).stream().filter(s -> s.size() == 1).toList());
        assertTrue(patch.stones(9, true).stream().anyMatch(s -> s.size() < 1 && s.y() > 1));
        assertFalse(patch.dust(9).isEmpty());
        var rim = patch.stones(34, true);
        assertFalse(rim.isEmpty());
        assertTrue(rim.stream().allMatch(s -> s.y() < 0));
        for (int time : new int[] {42, -1}) {
            assertTrue(patch.stones(time, true).isEmpty());
            assertTrue(patch.dust(time).isEmpty());
        }
        assertEquals(crest, patch.stones(8.0 / 3, false));
        assertNotEquals(crest, new Paving(55).stones(8.0 / 3, false));
    }
}
