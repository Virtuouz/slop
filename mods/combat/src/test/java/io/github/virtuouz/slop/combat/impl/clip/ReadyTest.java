package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import org.junit.jupiter.api.Test;

class ReadyTest {
    @Test
    void theIndicatorIsFullExactlyWhenTheNextMoveMayBegin() {
        for (DrawingTest.Drawn move : DrawingTest.all()) {
            for (String node : move.plan().graph().nodes().keySet()) {
                Run run = move.run(node, false);
                double open = Math.min(Rules.open(run), run.end());
                for (float full : new float[] {5, 12.5F, 20}) {
                    int last = 0;
                    for (double now = run.start(); now < open; now += 0.25) {
                        int ticks = Ready.ticks(run, now, full);
                        assertTrue(ticks >= last && ticks < full, node + " at " + now);
                        last = ticks;
                    }
                    assertEquals(0, Ready.ticks(run, run.start(), full));
                    assertTrue(Ready.ticks(run, open, full) >= full, node + " isn't full");
                }
            }
        }
    }
}
