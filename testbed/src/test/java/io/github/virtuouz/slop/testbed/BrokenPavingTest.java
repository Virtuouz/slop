package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BrokenPavingTest {
    @Test
    void threeDeparturesAcrossTheOldGuard() {
        assertEquals(3, BrokenPaving.SLIPS.size());
        for (var slip : BrokenPaving.SLIPS) {
            assertTrue(slip.hidden(slip.leave()));
            assertFalse(slip.visible(slip.leave()));
            assertTrue(slip.visible(slip.echo()));
            assertFalse(slip.hidden(slip.returnAt()));
            assertFalse(slip.visible(slip.fade()));
            double origin = BrokenPaving.sample(false, slip.leave())[1];
            double end = BrokenPaving.sample(false, slip.returnAt() + 6)[1];
            assertEquals(3.5, slip.direction() * (end - origin), .5);
        }
    }

    @Test
    void stonesRiseOnlyAsTheDiveLands() {
        assertTrue(BrokenPaving.sample(true, 1217)[2] > 0);
        assertEquals(0, BrokenPaving.sample(true, 1218)[2]);
        for (int i = 0; i < 9; i++) {
            assertEquals(0, BrokenPaving.heave(1217, i));
            assertTrue(BrokenPaving.heave(1222, i) > .45);
            assertEquals(0, BrokenPaving.heave(1244, i));
        }
    }

    @Test
    void stageIncludesBothHandles() {
        Scene scene = Scene.load("s13");
        assertEquals("4:3", scene.aspect());
        assertTrue(scene.time(93) < scene.end());
        assertTrue(scene.time(94) >= scene.end());
        assertEquals(4, scene.time(6));
    }
}
