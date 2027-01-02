package io.github.virtuouz.slop.combat.impl.weapon.spear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SpearStepTest {
    @Test
    void stopsAtTheBoxEvenOnADiagonal() {
        var own = new AABB(-.3, 0, -.3, .3, 1.8, .3);
        for (var other : java.util.List.of(own.move(0, 0, 2.4), own.move(1.9, 0, 1.9))) {
            var step =
                    SpearStep.limit(
                            own, other, other.getCenter().subtract(own.getCenter()).scale(.3));
            assertEquals(1.6, SpearStep.gap(own.move(step), other), 1e-6);
        }
        assertEquals(0, SpearStep.limit(own, own.move(0, 0, 1), new Vec3(0, .2, .4)).z);
        assertEquals(.2, SpearStep.limit(own, own.move(0, 0, 1), new Vec3(0, .2, .4)).y);
    }

    @Test
    void withdrawsBeforeTheLastThrustOnlyAtCloseRange() {
        assertEquals(0, SpearStep.withdrawal(1.4));
        assertEquals(.6, SpearStep.withdrawal(1), 1e-6);
        assertEquals(0, SpearStep.ease(0));
        assertEquals(.5, SpearStep.ease(3));
        assertEquals(1, SpearStep.ease(6));
    }
}
