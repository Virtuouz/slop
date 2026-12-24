package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class SwingTimerTest {
    private static final ResourceLocation SWORD = ResourceLocation.parse("test:sword");
    private static final double SPEED = 1.6;

    private static final Attack SWING = new Attack(new Arc(3, 90, 3), 0.5, 1, 1, 0);

    private static final Moveset WEAPON =
            new Moveset(
                    false,
                    0.6,
                    List.of(SWING, SWING, SWING),
                    Optional.empty(),
                    Optional.empty(),
                    1);

    private static int step(SwingTimer timer, long now) {
        return timer.start(now, 1, SWORD, WEAPON, SPEED).map(SwingTimer.Swing::step).orElse(-1);
    }

    /** Swings in a run of ticks, by someone who asks on every one. */
    private static int swings(double tolerance, int ticks) {
        SwingTimer timer = new SwingTimer();
        int swings = 0;
        for (long now = 0; now < ticks; now++) {
            if (timer.start(now, tolerance, SWORD, WEAPON, SPEED).isPresent()) {
                swings++;
            }
        }
        return swings;
    }

    @Test
    void aSwingTakesAsLongAsTheAttackSpeedSays() {
        assertEquals(12.5, SwingTimer.length(SWING, SPEED), 1.0E-9);
        assertEquals(80, swings(0, 1000));
    }

    @Test
    void askingEarlyGainsNoTime() {
        // A tick of tolerance lets one swing through early, never each of them.
        assertEquals(81, swings(1, 1000));
    }

    @Test
    void aSwingMayStartOneTickEarly() {
        SwingTimer timer = new SwingTimer();
        assertEquals(0, step(timer, 100));
        assertEquals(-1, step(timer, 111));
        assertEquals(1, step(timer, 112));
    }

    @Test
    void aLateMessageDoesNotRefuseTheNextOne() {
        SwingTimer timer = new SwingTimer();
        step(timer, 0);
        assertEquals(1, step(timer, 15));
        assertEquals(2, step(timer, 25));
    }

    @Test
    void theComboGoesOnOnlyWithoutAPause() {
        SwingTimer timer = new SwingTimer();
        assertEquals(0, step(timer, 0));
        assertEquals(1, step(timer, 13));
        assertEquals(2, step(timer, 26));
        assertEquals(0, step(timer, 39));
        // The swing ends at 50, and the combo waits one swing more.
        assertEquals(1, step(timer, 62));
        assertEquals(0, step(timer, 120));
        timer.resetCombo();
        assertFalse(timer.free(121, 1));
        assertEquals(0, step(timer, 133));
        assertTrue(timer.free(200, 0));
    }

    @Test
    void aHeavyAttackTakesItsOwnTimeAndEndsTheCombo() {
        Attack heavy = new Attack(new Arc(3, 90, 3), 0.55, 1.6, 1.8, 15);
        Moveset weapon =
                new Moveset(
                        false, 0.6, List.of(SWING, SWING), Optional.of(heavy), Optional.empty(), 1);
        SwingTimer timer = new SwingTimer();
        assertEquals(0, timer.start(0, 0, SWORD, weapon, SPEED).orElseThrow().step());
        assertTrue(timer.startHeavy(5, 1, weapon, SPEED).isEmpty());
        assertEquals(20, timer.startHeavy(13, 0, weapon, SPEED).orElseThrow().length(), 1.0E-9);
        assertFalse(timer.free(31, 0));
        assertEquals(0, timer.start(33, 0, SWORD, weapon, SPEED).orElseThrow().step());
        assertTrue(new SwingTimer().startHeavy(0, 0, WEAPON, SPEED).isEmpty());
    }
}
