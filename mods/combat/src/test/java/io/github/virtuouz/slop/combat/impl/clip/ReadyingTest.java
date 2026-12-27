package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReadyingTest {
    private static final int HOLD = 6;

    private final AttackKey key = new AttackKey();
    private final Presses presses = new Presses();
    private int held;

    /** One tick of the player's game, with a weapon that has moves or one that doesn't. */
    private Readying tick(long now, boolean click, boolean down, boolean moves) {
        if (click) {
            key.press(now + 1, 1, () -> false, true);
        }
        key.tick(now + 1, down, false, HOLD);
        if (moves) {
            presses.tick(key, Steering.NONE, true, true, (kind, steered) -> {});
        }
        held = key.coming() ? held + 1 : 0;
        boolean heavy = key.wanted() != AttackKey.Kind.LIGHT;
        return Readying.of(key.coming(), moves, heavy, held);
    }

    private List<Readying> press(int ticks, boolean moves) {
        List<Readying> shown = new ArrayList<>();
        for (int now = 0; now < 10; now++) {
            shown.add(tick(now, now == 0, now < ticks, moves));
        }
        return shown;
    }

    @Test
    void aTapShowsNothingBeforeItsMove() {
        assertTrue(press(2, true).stream().allMatch(Readying.NOTHING::equals));
    }

    @Test
    void holdingShowsOnlyTheHeavyMove() {
        List<Readying> shown = press(9, true);
        assertTrue(shown.contains(Readying.MOVE), shown::toString);
        assertTrue(shown.stream().noneMatch(Readying.SWING::equals), shown::toString);
        // Once it is asked for, the move itself shows.
        assertEquals(Readying.NOTHING, shown.getLast());
    }

    @Test
    void aSecondClickShowsNothingWhileTheFirstMoveStillRuns() {
        List<Readying> shown = new ArrayList<>(press(1, true));
        // Until then a click is lost; from then on it counts, though the move is still to be seen.
        key.busyUntil(14);
        for (int now = 10; now < 20; now++) {
            boolean click = now == 11 || now == 15;
            shown.add(tick(now, click, click || now == 16, true));
            assertEquals(now == 15 || now == 16, held > 0);
        }
        assertTrue(shown.stream().allMatch(Readying.NOTHING::equals), shown::toString);
    }

    @Test
    void aWeaponWithoutMovesStillWindsUp() {
        assertEquals(Readying.SWING, press(4, false).getFirst());
    }
}
