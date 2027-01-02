package io.github.virtuouz.slop.combat.impl.move.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TurnSampleTest {
    @Test
    void firstStepAndEveryOtherStepRegardlessOfWorldTick() {
        for (double start : new double[] {104, 105, 104.75, 105.75}) {
            for (int step = 1; step <= 10; step++) {
                assertEquals(step % 2 == 1, Sync.turnSample((long) start + step, start));
            }
        }
    }
}
