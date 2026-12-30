package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PressesTest {
    private static final int HOLD = 6;
    private static final Steering FORWARD = Steering.of(1.0, 0);
    private static final Steering LEFT = Steering.of(0.0, 1);

    private final AttackKey key = new AttackKey();
    private final Presses presses = new Presses();
    private final List<String> sent = new ArrayList<>();

    private boolean tick(long now, int clicks, boolean down, boolean heavy, boolean paid) {
        if (clicks > 0) {
            key.press(now + 1, clicks, () -> false, heavy);
        }
        key.tick(now + 1, down, false, HOLD);
        return presses.tick(
                key,
                now == 0 ? FORWARD : LEFT,
                heavy,
                paid,
                (kind, held) -> sent.add(kind + " " + held.code() + " " + now));
    }

    @Test
    void newestBufferedDownStartsItsOwnHoldClock() {
        key.buffer(1, 7);
        tick(0, 1, true, true, true);
        tick(1, 1, true, true, true);
        for (int i = 2; i <= 6; i++) tick(i, 0, true, true, true);
        assertEquals(List.of("PRESS 3 0", "PRESS 1 1", "HOLD 1 6"), sent);
    }

    @Test
    void ordinarySwingReplacesATapAndForgetsItOnGuard() {
        key.swing(20, 10, 6);
        key.press(9, 1, () -> false, true);
        assertFalse(key.coming());
        key.press(10, 1, () -> false, true);
        key.tick(10, false, false, HOLD);
        assertEquals(AttackKey.Kind.LIGHT, key.wanted());
        key.press(11, 1, () -> false, true);
        assertNull(key.wanted());
        assertTrue(key.coming());
        key.guard(true);
        assertFalse(key.coming());
    }

    @Test
    void aTapIsAPressAndARelease() {
        tick(0, 1, true, true, true);
        tick(1, 0, true, true, true);
        tick(2, 0, false, true, true);
        tick(3, 0, false, true, true);
        assertEquals(List.of("PRESS 3 0", "RELEASE 3 2"), sent);
        // Today's swing would begin with this.
        assertNull(key.wanted());
    }

    @Test
    void holdingIsSaidOnceWithTheKeysOfThePress() {
        for (int now = 0; now < 12; now++) {
            tick(now, now == 0 ? 1 : 0, true, true, true);
        }
        assertEquals(List.of("PRESS 3 0", "HOLD 3 5"), sent);
    }

    @Test
    void withoutAHeavyMoveOnlyThePressCounts() {
        tick(0, 1, true, false, true);
        tick(1, 0, false, false, true);
        assertEquals(List.of("PRESS 3 0"), sent);
    }

    @Test
    void whoIsTiredHearsItAndSaysNothing() {
        boolean refused = false;
        for (int now = 0; now < 7; now++) {
            refused |= !tick(now, now == 0 ? 1 : 0, true, true, false);
        }
        assertTrue(refused);
        assertEquals(List.of("PRESS 3 0"), sent);
    }

    @Test
    void inTheMiddleOfAMoveNothingIsSaid() {
        key.busyUntil(16);
        tick(8, 1, true, true, true);
        tick(9, 0, false, true, true);
        assertEquals(List.of(), sent);
        assertFalse(key.coming());
        tick(17, 1, false, true, true);
        assertEquals(List.of("PRESS 1 17", "RELEASE 1 17"), sent);
    }
}
