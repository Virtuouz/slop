package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChakramLookTest {
    @Test
    void plainRingHasAnOpenRimAndAGripAtBothSlotSizes() {
        var request =
                new WeaponLook.Request(
                        "chakram", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        var files = WeaponLookTest.SHIPPED;
        var look = WeaponLook.compose(files, request, MaterialColors.of(0xB4B6C0));
        assertTrue(WeaponGeometry.compose(files, request, "", "").isPresent());
        for (var slot : java.util.List.of(look.icon(), look.picture())) {
            int n = slot.size();
            int x = n / 2;
            assertNotEquals(0, slot.colors()[n + x]);
            assertEquals(0, slot.colors()[n * (n / 4) + x]);
            assertNotEquals(0, slot.colors()[n * x + x]);
        }
    }
}
