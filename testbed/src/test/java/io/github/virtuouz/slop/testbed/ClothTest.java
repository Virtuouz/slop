package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

class ClothTest {
    @Test
    void spinDashAndReplay() {
        var cut =
                new Cloth.Cut(
                        "chest", 0, 0, 3, 3, 8, 16, 10, 0, 0, .2, .035, .12, "181730", "b93454");
        var strip = new Cloth(cut);
        Vec3 tip = null;
        for (int take = 0; take < 2; take++) {
            for (int frame = 0; frame <= 60; frame++) {
                var p = new Vec3(240000000, 0, -Math.max(0, frame - 45) * 2);
                var joint =
                        new Cloth.Joint(
                                p,
                                new Quaternionf()
                                        .rotationY(
                                                (float) (Math.min(frame, 45) * 2 * Math.PI / 45)));
                strip.sample(frame / 3.0, joint);
                Vec3 before = strip.point(8);
                strip.sample(frame / 3.0, joint);
                assertEquals(before, strip.point(8));
                for (int i = 1; i <= 8; i++) {
                    assertEquals(2, strip.point(i).distanceTo(strip.point(i - 1)), 1e-5);
                    assertTrue(strip.point(i).z >= 2.99999);
                }
            }
            assertTrue(strip.point(8).z > 9);
            if (take == 0) tip = strip.point(8);
            else assertEquals(tip, strip.point(8));
        }
    }
}
