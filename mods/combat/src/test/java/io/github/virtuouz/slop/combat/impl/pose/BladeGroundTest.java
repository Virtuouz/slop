package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.core.api.combat.BladeModel;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

class BladeGroundTest {
    private static final Vec3 GRIP = new Vec3(0, 1, 0.5);
    private static final Vec3 WAY = new Vec3(1, 0, 0);
    private static final BladeModel.Point END = new BladeModel.Point(1, 0);
    private static final BladeModel.Outline STRAIGHT =
            new BladeModel.Outline(0, 0, 1, List.of(END));

    @Test
    void itTouchesTheStepUnderItsPointEvenWhenTheFeetAreHigher() {
        for (double height : new double[] {-0.5, 0, 0.5, 1}) {
            VoxelShape floor = Shapes.box(1, height - 1, 0, 3, height, 1);
            double angle = BladeGround.angle(STRAIGHT, 2, GRIP, WAY, List.of(floor), 0);
            assertEquals(height, GRIP.y + 2 * Math.sin(angle), 1E-6);
        }
        assertEquals(-0.3, BladeGround.angle(STRAIGHT, 2, GRIP, WAY, List.of(), -0.3));
    }

    @Test
    void theContactFollowsAFlightOfStepsInEitherDirection() {
        var steps =
                Shapes.or(
                        Shapes.box(0, -1, 0, 1, 0, 1),
                        Shapes.box(1, -1, 0, 2, 0.5, 1),
                        Shapes.box(2, -1, 0, 3, 1, 1));
        for (int side : new int[] {1, -1}) {
            Vec3 start = new Vec3(side > 0 ? 0.25 : 2.65, 1, 0.5);
            double angle =
                    BladeGround.angle(STRAIGHT, 2, start, WAY.scale(side), List.of(steps), 0.1);
            if (side > 0) {
                assertEquals(0, angle, 1E-6);
            } else {
                // The blade reaches the lowest tread.
                assertEquals(-Math.PI / 6, angle, 1E-6);
            }
        }
    }

    @Test
    void aCurvedBackCanRestOnAnEarlierStair() {
        var back = new BladeModel.Point(0.75F, 0.125F);
        var blade = new BladeModel.Outline(0, 0, 1, List.of(back, END));
        var tread = Shapes.box(1, 0, 0, 1.6, 0.5, 1);
        var floor = Shapes.box(0, -1, 0, 3, 0, 1);
        double angle = BladeGround.angle(blade, 2, GRIP, WAY, List.of(tread, floor), 0);
        assertEquals(0.5, GRIP.y + 1.5 * Math.sin(angle) - 0.25 * Math.cos(angle), 1E-6);
    }
}
