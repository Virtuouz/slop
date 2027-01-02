package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ChainSaberLookTest {
    @Test
    void plainSaberHasBothSlotSizesAndHeldGeometry() {
        var files = WeaponLookTest.SHIPPED;
        var request =
                new WeaponLook.Request(
                        "chain_saber", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        var look = WeaponLook.compose(files, request, MaterialColors.of(0xB4B6C0));
        for (var part : new String[] {"live_link", "live_saber"}) {
            for (var suffix : new String[] {".png", "_icon.png"}) {
                var file =
                        ResourceLocation.parse(
                                "slop_weapons:weapon_looks/chain_saber/" + part + suffix);
                assertTrue(files.image(file).isPresent(), file.toString());
            }
        }
        for (var slot : java.util.List.of(look.picture(), look.icon())) {
            assertTrue(java.util.Arrays.stream(slot.colors()).anyMatch(pixel -> pixel != 0));
        }
        assertTrue(WeaponGeometry.compose(files, request, "", "").isPresent());
    }
}
