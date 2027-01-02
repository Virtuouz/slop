package io.github.virtuouz.slop.combat.client.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.pose.Waiting;
import java.io.DataInputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class PoleCarrySwapTest {
    private static Stance guard(String name, int side) throws IOException {
        try (var in = new DataInputStream(PoleCarry.class.getResourceAsStream("/guards.bin"))) {
            return Waiting.read(in, Waiting.row(name), side);
        }
    }

    @Test
    void switchKeepsThePreviousGripAndReachesTheNewOneInFiveTicks() throws IOException {
        for (int side : new int[] {1, -1}) {
            var hammer = new PoleCarry("great_hammer", side, null);
            var start = hammer.sample(false, guard("great_hammer", side), 0, 0, 1);
            var scythe = new PoleCarry("scythe", side, hammer);
            var end = guard("scythe", side);
            var last = start;
            for (int i = 0; i <= 20; i++) {
                var next = scythe.sample(false, end, 0, i == 0 ? 0 : .25f, 1);
                float t = i / 20f;
                float u = t * t * (3 - 2 * t);
                for (boolean main : new boolean[] {true, false}) {
                    var a = (main ? start.main() : start.other()).fist();
                    var b = (main ? end.main() : end.other()).fist();
                    var hand = (main ? next.main() : next.other()).fist();
                    assertEquals(a.distance(b) * u, a.distance(hand), .0001f);
                }
                var from = last.solveGuard(side, false, true).other().turn();
                var to = next.solveGuard(side, false, true).other().turn();
                assertTrue(Math.abs(from.dot(to)) > .99f, "Arm jump at " + i);
                last = next;
            }
        }
    }
}
