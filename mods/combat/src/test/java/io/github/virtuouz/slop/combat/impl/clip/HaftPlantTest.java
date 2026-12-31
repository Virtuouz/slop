package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HaftPlantTest {
    @Test
    void releaseAndSwitchOnTheKey() {
        var marks =
                Map.of("pin_head_0", 1.5, "free_head_0", 4.0, "pin_off_1", 4.0, "free_off_1", 5.5);
        assertNull(HaftPlant.active(marks, 1));
        assertEquals("pin_head_0", HaftPlant.active(marks, 1.5));
        assertEquals("pin_off_1", HaftPlant.active(marks, 4));
        assertNull(HaftPlant.active(marks, 5.5));
    }

    @Test
    void pickUpOncePerVisitEvenAtTheWorldBorder() {
        var plant = new HaftPlant();
        var first = new Vec3(15000000.125, 42, -15000000.25);
        var next = first.add(.125, 1, -.25);
        assertEquals(Vec3.ZERO, plant.shift("pin_main_0", 2, 3, "vault", first));
        assertEquals(first, next.add(plant.shift("pin_main_0", 2, 3, "vault", next)));
        assertEquals(Vec3.ZERO, plant.shift("pin_main_0", 2, 7, "vault", next));
        plant.clear();
        assertEquals(Vec3.ZERO, plant.shift("pin_main_0", 2, 7, "vault", first));
    }
}
