package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PoleJoinTest {
    @Test
    void halfTurnTakesFourTicksWithoutMovingThePlant() {
        var knee = new PoleJoin.Knee();
        var start = new Limb(new Vector3f(), new Quaternionf(), new Bend(.8f, 6, 0));
        var sole = start.point(new Vector3f(0, 12, 0));
        var reverse =
                new Limb(
                        start.at(),
                        new Quaternionf().rotationAxis(3.13f, new Vector3f(sole).normalize()),
                        start.bend());
        var last = knee.at(start, 0);
        for (int i = 1; i <= 16; i++) {
            var leg = knee.at(reverse, i / 4.0);
            assertEquals(0, sole.distance(leg.point(new Vector3f(0, 12, 0))), 1e-4);
            assertTrue(Math.abs(last.turn().dot(leg.turn())) > .995f);
            assertEquals(1, Math.abs(leg.turn().dot(knee.at(reverse, i / 4.0).turn())), 1e-5);
            last = leg;
        }
        assertEquals(1, Math.abs(last.turn().dot(reverse.turn())), 1e-5);
    }
}
