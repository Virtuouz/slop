package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.entity.Glide;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class GlideTest {
    /** A frame at 60 a second. */
    private static final double FRAME = 1 / 3.0;

    private static double place(Glide<Vector3d> glide, double tick, double made) {
        return glide.show(tick, new Vector3d(made, 0, 0)).x;
    }

    /** What is drawn, frame by frame, when one animation follows the other at tick 10. */
    private static double[] drawn(
            DoubleUnaryOperator before, DoubleUnaryOperator after, double ticks) {
        Glide<Vector3d> glide = Glide.moving();
        double[] drawn = new double[120];
        for (int i = 0; i < drawn.length; i++) {
            double tick = i * FRAME;
            double made = (tick < 10 ? before : after).applyAsDouble(tick);
            if (i == 30) {
                glide.join(tick, new Vector3d(made, 0, 0), ticks);
            }
            drawn[i] = place(glide, tick, made);
        }
        return drawn;
    }

    @Test
    void neitherJumpsNorStopsAtAJoin() {
        // It moves up at 2 a tick, and the next animation comes from elsewhere and moves down.
        double[] drawn = drawn(t -> 2 * t, t -> 100 - t, 12);
        for (int i = 2; i < drawn.length; i++) {
            double jerk = drawn[i] - 2 * drawn[i - 1] + drawn[i - 2];
            assertTrue(Math.abs(jerk) < 0.7, "Frame " + i + ": " + jerk);
        }
        assertEquals(20 + 2 * FRAME, drawn[31], 0.2);
    }

    @Test
    void isTheNewAnimationOnceItHasArrived() {
        double[] drawn = drawn(t -> 5, t -> Math.sin(t), 9);
        assertEquals(Math.sin(57 * FRAME), drawn[57], 1.0E-9);
        assertEquals(Math.sin(100 * FRAME), drawn[100], 1.0E-9);
    }

    @Test
    void changesNothingBetweenClipsThatJoinByThemselves() {
        double[] drawn = drawn(t -> 3 * t, t -> 3 * t, 20);
        for (int i = 0; i < drawn.length; i++) {
            assertEquals(3 * i * FRAME, drawn[i], 1.0E-6);
        }
    }

    @Test
    void turnsTheShortWay() {
        Glide<Quaterniond> glide = Glide.turning();
        glide.show(0, new Quaterniond().rotationZ(Math.toRadians(170)));
        Quaterniond made = new Quaterniond().rotationZ(Math.toRadians(-170));
        assertEquals(Math.toRadians(20), glide.gap(1, made), 1.0E-6);
        glide.join(1, made, 10);
        glide.show(1, made);
        double half = 0;
        for (double tick = 1.5; tick <= 6; tick += 0.5) {
            Quaterniond shown = glide.show(tick, made);
            half = shown.transform(new Vector3d(1, 0, 0)).x;
        }
        assertEquals(-1, half, 1.0E-6);
    }

    @Test
    void tellsABoneTheTurnItWasGiven() {
        Random random = new Random(279);
        for (int i = 0; i < 1000; i++) {
            Quaterniond turn =
                    new Quaterniond()
                            .rotationZYX(
                                    random.nextDouble(-3, 3),
                                    random.nextDouble(-1.5, 1.5),
                                    random.nextDouble(-3, 3));
            Vector3d angles = SmoothJoins.angles(turn);
            Quaterniond back = new Quaterniond().rotationZYX(angles.z, angles.y, angles.x);
            assertEquals(1, Math.abs(back.dot(turn)), 1.0E-6);
        }
    }

    @Test
    void forgetsWhatWasDrawnLongAgo() {
        Glide<Vector3d> glide = Glide.moving();
        place(glide, 0, 50);
        glide.join(40, new Vector3d(1, 0, 0), 10);
        assertEquals(1, place(glide, 40, 1), 1.0E-9);
    }
}
