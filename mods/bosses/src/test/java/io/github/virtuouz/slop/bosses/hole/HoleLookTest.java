package io.github.virtuouz.slop.bosses.hole;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HoleLookTest {
    @Test
    void aimedSoThatTheViewerLooksOnTheDiskFromSoHigh() {
        for (Vec3 viewer :
                new Vec3[] {
                    new Vec3(10, -30, 5),
                    new Vec3(0, -30, 0),
                    new Vec3(-4, 0, 0),
                    new Vec3(0, 20, -20)
                }) {
            HoleLook look = HoleLook.DEFAULT.aimedAt(viewer, 9, 12);
            double sine = look.axis().dot(viewer.normalize());
            assertEquals(Math.sin(Math.toRadians(9)), sine, 1.0E-4, viewer.toString());
        }
    }
}
