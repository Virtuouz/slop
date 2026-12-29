package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlameFieldTest {
    private static final FlameField.Paint PAINT =
            new FlameField.Paint(0x000000, 0x100000, 0.9F, 0xff5500, 0xffcc88, 1, 0);

    private static FlameField stepped(int seed, int steps) {
        FlameField field = new FlameField(48, 24, seed);
        for (int i = 0; i < steps; i++) {
            field.step(0.02F, 0.02F, 6, 2.2F, 0.6F, 0.5F, 0, 1, 0.07F);
        }
        return field;
    }

    private static int burning(FlameField field) {
        int count = 0;
        for (int y = 0; y < field.high; y++) {
            for (int x = 0; x < field.wide; x++) {
                count += field.burns(x, y) ? 1 : 0;
            }
        }
        return count;
    }

    /** House rule: never a still fire. Over a long time no two pictures are the same. */
    @Test
    void neverStandsStillAndNeverRepeats() {
        FlameField field = stepped(3, 1);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        int[] cover = new int[48 * 24], light = new int[48 * 24];
        for (int i = 0; i < 600; i++) {
            field.step(0.02F, 0.02F, 6, 2.2F, 0.6F, 0.5F, 0, 1, 0.07F);
            field.paint(PAINT, cover, light);
            assertTrue(
                    seen.add(java.util.Arrays.hashCode(cover)),
                    "the picture of step " + i + " was there before");
        }
    }

    @Test
    void burnsAtTheRootAndEndsBeforeTheFarEdge() {
        for (int seed = 0; seed < 20; seed++) {
            FlameField field = stepped(seed * 977, 40);
            int root = 0, tip = 0;
            for (int x = 0; x < field.wide; x++) {
                root += field.burns(x, 0) ? 1 : 0;
                tip += field.burns(x, field.high - 1) ? 1 : 0;
            }
            assertTrue(root > field.wide / 2, "little fire at the root: " + root);
            assertTrue(tip < field.wide / 4, "the fire is cut off at the far edge: " + tip);
            int all = burning(field);
            assertTrue(all > 48 * 24 / 10 && all < 48 * 24 * 9 / 10, "fire on " + all + " pixels");
        }
    }

    @Test
    void theSameSeedGivesTheSameFireAndAnotherAnother() {
        int[] a = new int[48 * 24],
                b = new int[48 * 24],
                c = new int[48 * 24],
                light = new int[48 * 24];
        stepped(5, 30).paint(PAINT, a, light);
        stepped(5, 30).paint(PAINT, b, light);
        stepped(6, 30).paint(PAINT, c, light);
        assertEquals(java.util.Arrays.hashCode(a), java.util.Arrays.hashCode(b));
        assertTrue(java.util.Arrays.hashCode(a) != java.util.Arrays.hashCode(c));
    }

    @Test
    void whereFireEndsThereIsARimAndOutsideNothingCovers() {
        FlameField field = stepped(11, 40);
        int[] cover = new int[48 * 24], light = new int[48 * 24];
        field.paint(PAINT, cover, light);
        int rims = 0;
        for (int y = 0; y < field.high; y++) {
            for (int x = 0; x < field.wide; x++) {
                int pixel = cover[x + y * field.wide];
                if (!field.burns(x, y)) {
                    assertEquals(0, pixel);
                } else if (field.rim(x, y)) {
                    rims++;
                    // Fully there, and in the colors of the rim: more red than blue.
                    assertEquals(0xff, pixel >>> 24);
                    assertTrue((pixel >> 16 & 255) > (pixel & 255));
                } else {
                    assertEquals(Math.round(0.9F * 255), pixel >>> 24);
                }
            }
        }
        assertTrue(rims > field.wide, "hardly a rim: " + rims);
    }
}
