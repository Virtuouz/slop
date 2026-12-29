package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrailTest {
    private static Trail<Float> trail() {
        return new Trail<>(40, (a, b, k) -> a + (b - a) * k, (a, b) -> Math.abs(a - b) > 8);
    }

    /** It runs at 1 a tick until tick {@code stop} and stands from then on. */
    private static float place(float tick, int stop) {
        return Math.min(tick, stop);
    }

    /** Where a part hangs at a time, asked as often in a tick as there are pictures. */
    private static float hangs(float time, int pictures, float late, float sway, int stop) {
        Trail<Float> trail = trail();
        int whole = (int) Math.floor(time);
        for (int tick = 0; tick <= whole; tick++) {
            trail.tick(place(tick, stop), tick);
            // Pictures in between must not change what it remembers.
            for (int p = 1; p < pictures; p++) {
                float partial = p / (float) pictures;
                trail.late(place(tick + partial, stop), partial, late, sway);
            }
        }
        return trail.late(place(time, stop), time - whole, late, sway);
    }

    @Test
    void theRootIsHeldAndPartsFurtherOutFollowLater() {
        assertEquals(20.5F, hangs(20.5F, 1, 0, 0.5F, 100), 1e-4F);
        float near = hangs(20.5F, 1, 2, 0, 100), far = hangs(20.5F, 1, 6, 0, 100);
        assertEquals(18.5F, near, 1e-3F);
        assertEquals(14.5F, far, 1e-3F);
    }

    @Test
    void swingsPastWhereTheHolderStoppedAndSettles() {
        float most = 0;
        for (float time = 20; time < 40; time += 0.25F) {
            most = Math.max(most, hangs(time, 1, 6, 0.4F, 20));
        }
        assertTrue(most > 20.5F && most < 23, "swung to " + most);
        assertEquals(20, hangs(40, 1, 6, 0.4F, 20), 1e-4F);
        // Without sway it comes to rest and never passes it.
        for (float time = 20; time < 40; time += 0.25F) {
            assertTrue(hangs(time, 1, 6, 0, 20) <= 20 + 1e-4F);
        }
    }

    @Test
    void isTheSameAtEveryFrameRate() {
        for (float time = 18; time < 30; time += 0.5F) {
            assertEquals(hangs(time, 1, 5, 0.4F, 20), hangs(time, 12, 5, 0.4F, 20), 1e-4F);
        }
    }

    @Test
    void movesWithoutCornersBetweenTicks() {
        float before = hangs(15, 1, 5, 0.4F, 20), step = 0;
        for (float time = 15.125F; time < 34; time += 0.125F) {
            float now = hangs(time, 1, 5, 0.4F, 20);
            float moved = now - before;
            assertTrue(Math.abs(moved - step) < 0.09F || time < 15.2F, "a jerk at " + time);
            step = moved;
            before = now;
        }
    }

    @Test
    void nothingTrailsAfterATeleportOrATimeOutOfView() {
        Trail<Float> trail = trail();
        for (int tick = 0; tick < 10; tick++) {
            trail.tick((float) tick, tick);
        }
        trail.tick(100F, 10);
        assertEquals(100, trail.late(100F, 0, 6, 0.4F), 1e-4F);
        trail.tick(101F, 11);
        trail.tick(105F, 30);
        assertEquals(105, trail.late(105F, 0, 6, 0.4F), 1e-4F);
    }
}
