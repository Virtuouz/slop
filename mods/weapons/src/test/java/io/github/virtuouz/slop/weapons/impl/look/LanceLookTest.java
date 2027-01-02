package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LanceLookTest {
    @Test
    void ironLanceHasBothInventoryPicturesAndAWorldModel() {
        var item = WeaponEntries.ITEMS.get("lance");
        assertTrue(item.combatTab() && item.twoHanded() && item.shield());
        var request =
                new WeaponLook.Request(
                        "lance", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        var files = WeaponLookTest.SHIPPED;
        assertTrue(WeaponGeometry.compose(files, request, "", "").isPresent());
        var result = WeaponLook.compose(files, request, MaterialColors.of(0xc8c8cc));
        for (var picture : List.of(result.picture(), result.icon())) {
            int n = picture.size();
            assertNotEquals(0, picture.colors()[n - 1]);
            assertNotEquals(0, picture.colors()[n * (n - 1)]);
        }
    }
}
