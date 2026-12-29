package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlumeFieldTest {
    private static final int WIDE = 32;
    private static final int HIGH = 72;
    private static final PlumeField.Paint PAINT =
            new PlumeField.Paint(0x080304, 0x4a0b0b, 0xd0261c, 0xffd9a0, 0.6F);

    private static void step(PlumeField plume) {
        plume.step(0.04F, 0.02F, 1.3F, 0.6F);
    }

    @Test
    void tipsNeverBurnIntoTheTopRow() {
        for (int seed = 0; seed < 16; seed++) {
            PlumeField plume = new PlumeField(WIDE, HIGH, seed);
            for (int tick = 0; tick < 200; tick++) {
                step(plume);
                for (int x = 0; x < WIDE; x++) {
                    assertFalse(plume.burns(x, HIGH - 1));
                }
            }
        }
    }

    @Test
    void puffsNeverBurnIntoTheSideColumns() {
        for (int seed = 0; seed < 16; seed++) {
            PlumeField plume = new PlumeField(WIDE, HIGH, seed);
            for (int tick = 0; tick < 200; tick++) {
                step(plume);
                for (int y = 0; y < HIGH; y++) {
                    assertFalse(plume.burns(0, y));
                    assertFalse(plume.burns(WIDE - 1, y));
                }
            }
        }
    }

    @Test
    void sparksSeparateAndBurnAway() {
        PlumeField plume = new PlumeField(WIDE, HIGH, 5);
        int releases = 0;
        boolean loose = false;
        for (int tick = 0; tick < 320; tick++) {
            plume.step(0.03F, 0.02F, 1.6F, 0.32F);
            boolean gap = false, spark = false;
            for (int y = HIGH * 2 / 3; y < HIGH; y++) {
                boolean fire = false;
                for (int x = 0; x < WIDE; x++) {
                    fire |= plume.burns(x, y);
                }
                spark |= gap && fire;
                gap |= !fire;
            }
            if (loose && !spark) {
                releases++;
            }
            loose = spark;
        }
        assertTrue(releases >= 10);
    }

    /** House rule: never a still fire. */
    @Test
    void neverStandsStillAndNeverRepeats() {
        PlumeField plume = new PlumeField(WIDE, HIGH, 5);
        int[] heat = new int[WIDE * HIGH], body = new int[WIDE * HIGH];
        int[] light = new int[WIDE * HIGH];
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            step(plume);
            plume.paint(PAINT, heat, body, light);
            assertTrue(seen.add(Arrays.hashCode(body) * 31 + Arrays.hashCode(heat)), "tick " + i);
        }
    }

    /** Drawn heat first and bodies last, a rim can't show on another tongue: they never share. */
    @Test
    void heatAndBodyNeverShareAPixel() {
        PlumeField plume = new PlumeField(WIDE, HIGH, 9);
        int[] heat = new int[WIDE * HIGH], body = new int[WIDE * HIGH];
        int[] light = new int[WIDE * HIGH];
        for (int i = 0; i < 120; i++) {
            step(plume);
            plume.paint(PAINT, heat, body, light);
            int bodies = 0;
            for (int at = 0; at < heat.length; at++) {
                boolean burns = plume.burns(at % WIDE, at / WIDE);
                assertFalse(heat[at] != 0 && body[at] != 0, "both at " + at);
                assertEquals(burns, body[at] != 0 || heat[at] >>> 24 == 255, "fire at " + at);
                bodies += body[at] != 0 ? 1 : 0;
            }
            assertTrue(bodies > WIDE * HIGH / 20, "a body to see, tick " + i);
        }
    }

    @Test
    void tonguesDifferFromEachOther() {
        PlumeField one = new PlumeField(WIDE, HIGH, 1), other = new PlumeField(WIDE, HIGH, 2);
        int[] heat = new int[WIDE * HIGH], light = new int[WIDE * HIGH];
        int[] first = new int[WIDE * HIGH], second = new int[WIDE * HIGH];
        for (int i = 0; i < 20; i++) {
            step(one);
            step(other);
        }
        one.paint(PAINT, heat, first, light);
        other.paint(PAINT, heat, second, light);
        assertNotEquals(Arrays.hashCode(first), Arrays.hashCode(second));
    }
}
