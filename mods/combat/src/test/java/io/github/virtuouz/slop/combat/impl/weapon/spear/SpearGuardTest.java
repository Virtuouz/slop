package io.github.virtuouz.slop.combat.impl.weapon.spear;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Sections;
import io.github.virtuouz.slop.combat.impl.pose.Waiting;
import java.io.IOException;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SpearGuardTest {
    @Test
    void reversalKeepsThePalmAndDoesNotSpendTimeTwice() {
        var join = new SpearJoin();
        for (double time : new double[] {0, .25, .25, .5, .75, 1}) {
            var turn = new Quaternionf().rotationY(time == 0 ? 0 : 2.9f);
            var sections =
                    new Sections(
                            4, 9, new Vector3f(), new Vector3f(0, 9, 0), new Quaternionf(), turn);
            var arm =
                    new Limb(
                            new Vector3f(),
                            new Quaternionf(),
                            new Bend(0, 4, 0, null, 1, null, sections));
            var shown = join.arm(arm, true, time, true);
            assertTrue(shown.end().angle() <= Math.toRadians(22) * time + 1e-5);
            assertTrue(
                    arm.point(new Vector3f(1, 9, 0)).distance(shown.point(new Vector3f(1, 9, 0)))
                            < 1e-5);
        }
    }

    @Test
    void firstStepCanKeepItsOpeningGuardOnEitherSide() throws IOException {
        try (var in =
                getClass()
                        .getResourceAsStream(
                                "/assets/slop_combat/slop_combat/clip/spear/main.clip")) {
            var clip = Clip.read(in.readAllBytes());
            for (int side : new int[] {-1, 1}) {
                var guard = Waiting.opening(clip, side);
                assertNotNull(guard);
                assertNotNull(guard.solveGuard(side, false, false));
            }
        }
    }
}
