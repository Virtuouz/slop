package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GlowPixelsTest {
    // One lit pixel, the third of the second row.
    private final GlowPixels pixels = new GlowPixels(8, 4, (x, y) -> x == 2 && y == 1);

    private boolean any(int left, int top, int right, int bottom) {
        return pixels.any(left / 8F, top / 4F, right / 8F, bottom / 4F);
    }

    @Test
    void findsAFaceThatCoversALitPixel() {
        assertTrue(any(2, 1, 3, 2));
        assertTrue(any(0, 0, 8, 4));
    }

    @Test
    void leavesOutAFaceThatOnlyTouchesIt() {
        assertFalse(any(0, 1, 2, 2));
        assertFalse(any(3, 1, 8, 2));
        assertFalse(any(2, 2, 3, 4));
        assertFalse(any(2, 0, 3, 1));
    }

    @Test
    void staysInsideThePicture() {
        assertFalse(pixels.any(0.9F, 0.9F, 1.5F, 1.5F));
    }
}
