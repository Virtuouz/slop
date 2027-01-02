package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class AnchorLookTest {
    @Test
    void plainStackHasAnIronIconAndBothModelParts() {
        var request =
                new WeaponLook.Request(
                        "anchor_chain", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        var files = WeaponLookTest.SHIPPED;
        var iron = new WeaponLook.Made(MaterialColors.of(0xc8c8cc), "");
        var look = WeaponLook.compose(files, request, iron, iron);
        assertEquals(7, look.gripX());
        assertEquals(26, look.gripY());
        assertTrue(look.icon().colors()[16 + 6] != 0);
        assertTrue(look.icon().colors()[13 * 16 + 3] != 0);
        var model = WeaponGeometry.compose(files, request, "", "").orElseThrow();
        assertTrue(model.head().id().getPath().contains("bill_anchor"));
        assertTrue(model.handle().id().getPath().contains("bar_chain"));
    }
}
