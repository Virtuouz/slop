package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class RopeDartModelTest {
    @Test
    void combatTabItemHasItsOwnIronModelAndSlotPictures() {
        var entry = WeaponEntries.ITEMS.get("rope_dart");
        assertTrue(entry.combatTab());
        var files = WeaponLookTest.SHIPPED;
        var plain =
                new WeaponLook.Request(
                        "rope_dart", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        assertEquals(ResourceLocation.parse("slop_weapons:braided_cord"), plain.handleId());
        assertEquals(ResourceLocation.parse("slop_weapons:shiv_blade"), plain.headId());
        assertTrue(WeaponGeometry.compose(files, plain, "", "").isPresent());
        var result = WeaponLook.compose(files, plain, MaterialColors.of(0xaabacc));
        for (var image : java.util.List.of(result.icon(), result.picture())) {
            assertTrue(Arrays.stream(image.colors()).filter(pixel -> pixel != 0).count() > 40);
        }
        for (var name : java.util.List.of("shiv_blade", "braided_cord")) {
            var base = "slop_weapons:weapon_looks/rope_dart/metal/" + name;
            assertTrue(files.image(ResourceLocation.parse(base + ".png")).isPresent());
            assertTrue(files.image(ResourceLocation.parse(base + "_icon.png")).isPresent());
        }
    }
}
