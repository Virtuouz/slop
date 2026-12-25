package io.github.virtuouz.slop.bosses.hole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LensTest {
    private final Lens lens = Lens.get();

    // The angle a ray has swept when it is gone again, or -1 if it falls in.
    private double swept(double b) {
        for (double psi = 0.01; psi < 3 * Math.PI; psi += 0.005) {
            float u = lens.u(b, psi);
            if (u == Lens.FALLEN) {
                return -1;
            }
            if (u == Lens.GONE) {
                return psi;
            }
        }
        return -1;
    }

    @Test
    void raysInsideTheShadowFallIn() {
        assertEquals(-1, swept(Lens.SHADOW * 0.98));
        assertTrue(swept(Lens.SHADOW * 1.05) > 0);
    }

    @Test
    void lightIsBentAsFarAsEinsteinSays() {
        // Far out by twice the horizon over the impact parameter.
        for (double b : new double[] {20, 50}) {
            assertEquals(2 / b, swept(b) - Math.PI, 0.4 / b);
        }
        // Near the shadow much further: round the back and more.
        assertTrue(swept(Lens.SHADOW * 1.02) > 1.8 * Math.PI);
    }

    @Test
    void theAngleOfADistanceFitsThePath() {
        for (double b : new double[] {1.5, 4, 12, 45}) {
            double angle = lens.angleAt(b, 0.02);
            assertEquals(0.02, lens.u(b, angle), 0.002, "b = " + b);
        }
    }
}
