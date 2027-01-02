package io.github.virtuouz.slop.combat.impl.weapon;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class LinkWindowsTest {
    @Test
    void onlyExperimentalMainGraphsOverrideTheirClock() {
        for (var name : new String[] {"mace", "glaive"}) {
            var table = LinkWindows.read(ResourceLocation.parse("slop_combat:" + name + "/main"));
            assertEquals(new WeaponRule.Window(0, 1, 0), table.get("*"));
        }
        for (var name :
                new String[] {
                    "sketch:cut",
                    "slop_combat:sword",
                    "slop_combat:battle_axe/main",
                    "slop_combat:mace/special",
                    "slop_combat:glaive/special"
                }) assertTrue(LinkWindows.read(ResourceLocation.parse(name)).isEmpty(), name);
        assertThrows(IllegalArgumentException.class, () -> new WeaponRule.Window(Double.NaN, 1, 0));
    }
}
