package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class HarpoonModelTest {
    @Test
    void combatTabItemHasItsOwnIronModelAndSlotPictures() {
        var entry = WeaponEntries.ITEMS.get("harpoon");
        assertTrue(entry.combatTab());
        var files = WeaponLookTest.SHIPPED;
        var plain =
                new WeaponLook.Request(
                        "harpoon", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        assertEquals(ResourceLocation.parse("slop_weapons:cheek_stock"), plain.handleId());
        assertEquals(ResourceLocation.parse("slop_weapons:fluke_bolt"), plain.headId());
        assertTrue(WeaponGeometry.compose(files, plain, "", "").isPresent());
        var result = WeaponLook.compose(files, plain, MaterialColors.of(0xaabacc));
        for (var image : java.util.List.of(result.icon(), result.picture())) {
            assertTrue(Arrays.stream(image.colors()).filter(pixel -> pixel != 0).count() > 40);
        }
        for (var name : java.util.List.of("fluke_bolt", "cheek_stock")) {
            var base = "slop_weapons:weapon_looks/harpoon/metal/" + name;
            assertTrue(files.image(ResourceLocation.parse(base + ".png")).isPresent());
            assertTrue(files.image(ResourceLocation.parse(base + "_icon.png")).isPresent());
        }
    }
}
