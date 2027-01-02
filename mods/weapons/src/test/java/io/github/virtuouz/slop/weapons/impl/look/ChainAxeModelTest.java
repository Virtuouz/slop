package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ChainAxeModelTest {
    @Test
    void combatTabItemHasItsOwnIronModelAndSlotPictures() {
        var entry = WeaponEntries.ITEMS.get("chain_axe");
        assertTrue(entry.combatTab());
        var files = WeaponLookTest.SHIPPED;
        var plain =
                new WeaponLook.Request(
                        "chain_axe", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        assertEquals(ResourceLocation.parse("slop_weapons:chain_grip"), plain.handleId());
        assertEquals(ResourceLocation.parse("slop_weapons:axe_head"), plain.headId());
        var model = WeaponGeometry.compose(files, plain, "", "").orElseThrow();
        assertTrue(model.head().boxes().size() > 1);
        assertTrue(model.head().facts().sockets().containsKey("detached"));
        var result = WeaponLook.compose(files, plain, MaterialColors.of(0xaabacc));
        for (var image : java.util.List.of(result.icon(), result.picture())) {
            assertTrue(Arrays.stream(image.colors()).filter(pixel -> pixel != 0).count() > 40);
        }
        for (var name : java.util.List.of("axe_head", "chain_grip")) {
            var base = "slop_weapons:weapon_looks/chain_axe/metal/" + name;
            assertTrue(files.image(ResourceLocation.parse(base + ".png")).isPresent());
            assertTrue(files.image(ResourceLocation.parse(base + "_icon.png")).isPresent());
        }
    }
}
