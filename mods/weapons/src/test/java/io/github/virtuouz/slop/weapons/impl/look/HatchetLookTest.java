package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class HatchetLookTest {
    @Test
    void ironPartsAndIcon() {
        var plain =
                new WeaponLook.Request(
                        "hatchet", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        assertEquals(ResourceLocation.parse("slop_weapons:axe_head"), plain.headId());
        assertEquals(ResourceLocation.parse("slop_weapons:short_grip"), plain.handleId());
        var result = WeaponLook.compose(WeaponLookTest.SHIPPED, plain, MaterialColors.of(0xB4B6C0));
        for (var picture : java.util.List.of(result.picture(), result.icon())) {
            assertTrue(
                    java.util.Arrays.stream(picture.colors()).filter(color -> color != 0).count()
                            > 20);
        }
    }
}
