package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Step;
import io.github.virtuouz.slop.combat.api.StepWay;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class StepMotionTest {
    private static final Vec3 AHEAD = new Vec3(0, 0, 1);

    // Sprinting, in blocks a tick.
    private static final double RUN = 0.28;

    private static Vec3 whole(StepMotion motion, Vec3 walking) {
        Vec3 sum = Vec3.ZERO;
        for (int tick = 0; tick < motion.ticks(); tick++) {
            sum = sum.add(motion.at(tick, walking));
        }
        return sum;
    }

    @Test
    void itGoesAsFarAsItSaysWhateverElseMovesThePlayer() {
        for (double distance : new double[] {0.8, 2, 3}) {
            for (Vec3 before : new Vec3[] {Vec3.ZERO, AHEAD.scale(0.1), AHEAD.scale(-0.1)}) {
                for (Vec3 walking : new Vec3[] {Vec3.ZERO, AHEAD.scale(0.1), AHEAD.scale(-0.2)}) {
                    var motion = new StepMotion(AHEAD, distance, 8, before, walking);
                    assertEquals(distance, whole(motion, walking).z, 1.0E-9);
                }
            }
        }
    }

    /** Three times as fast on foot is no longer lunge. */
    @Test
    void speedDoesNotMultiplyIt() {
        for (double speed : new double[] {0.1, RUN, 3 * RUN}) {
            Vec3 walking = AHEAD.scale(speed);
            var motion = new StepMotion(AHEAD, 2.5, 8, walking, walking);
            assertTrue(whole(motion, walking).z <= Math.max(2.5, speed * 8) + 1.0E-9);
        }
    }

    @Test
    void itNeverGoesFasterThanABodyCan() {
        assertEquals(
                3, whole(new StepMotion(AHEAD, 6, 6, Vec3.ZERO, Vec3.ZERO), Vec3.ZERO).z, 1.0E-9);
    }

    /** From a run into the step and out into a run again, without a jerk or a stop. */
    @Test
    void nobodyCanTellWhereItBeginsAndEnds() {
        for (double speed : new double[] {0, 0.13, RUN}) {
            Vec3 walking = AHEAD.scale(speed);
            var motion = new StepMotion(AHEAD, 3, 11, walking, walking);
            double last = speed;
            for (int tick = 0; tick < motion.ticks(); tick++) {
                double now = motion.at(tick, walking).z;
                assertTrue(Math.abs(now - last) < 0.2, "from " + last + " to " + now);
                assertTrue(now > 0.3 * speed, "nearly stops at " + tick + ": " + now);
                last = now;
            }
            assertEquals(speed, last, 0.05);
        }
    }

    @Test
    void theTimesAreToldByTheAttack() {
        assertEquals(new StepMotion.Window(0, 7), window(1, 0, 1, 7, 24));
        // Half of the way back, too.
        assertEquals(new StepMotion.Window(4, 12), window(1, 0.5, 1.5, 7, 24));
        // Too far for the time: it takes longer, but not longer than the swing.
        assertEquals(new StepMotion.Window(0, 6), window(3, 0, 1, 2, 12));
        assertEquals(new StepMotion.Window(0, 5), window(3, 0, 1, 2, 5));
        assertEquals(1, window(3, 2, 2, 2, 5).ticks());
    }

    /** Two blocks in a quarter of a second, most of them in its middle: a push and no stroll. */
    @Test
    void aDashIsABurst() {
        StepMotion.Window window = window(2, 0.4, 1, 9, 26);
        assertEquals(new StepMotion.Window(4, 5), window);
        var motion = new StepMotion(AHEAD, 2, window.ticks(), Vec3.ZERO, Vec3.ZERO);
        double middle = 0;
        for (int tick = 0; tick < 3; tick++) {
            middle += motion.at(tick, Vec3.ZERO).z;
        }
        assertTrue(middle > 1.6, "in three ticks: " + middle);
        assertTrue(motion.at(4, Vec3.ZERO).z < 0.1, "it stops at once");
    }

    private static StepMotion.Window window(
            double distance, double from, double to, int hit, double length) {
        Step step = new Step(distance, from, to, 0, Optional.of(StepWay.FORWARD), false);
        return StepMotion.Window.of(step, hit, length);
    }

    @Test
    void aHopIsAsHighAsItSays() {
        for (double height : new double[] {0.1, 0.4, 1}) {
            double at = 0;
            for (double up = StepMotion.lift(height); up > 0; up = (up - 0.08) * 0.98) {
                at += up;
            }
            assertEquals(height, at, 0.001);
        }
        assertEquals(0, StepMotion.lift(0));
    }
}
