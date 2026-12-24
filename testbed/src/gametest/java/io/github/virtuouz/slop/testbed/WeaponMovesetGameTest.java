package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Movesets;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The weapon mod gives its weapons movesets by data only, so only both mods together show it. */
public final class WeaponMovesetGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void theWeaponsHaveTheirMovesets(GameTestHelper helper) {
        for (String name : new String[] {"sword", "dagger", "hammer"}) {
            ItemStack stack =
                    new ItemStack(
                            BuiltInRegistries.ITEM.get(
                                    ResourceLocation.fromNamespaceAndPath("slop_weapons", name)));
            String moveset =
                    Movesets.of(helper.getLevel().registryAccess(), stack)
                            .map(found -> found.id().toString())
                            .orElse("none");
            helper.assertTrue(moveset.equals("slop_combat:" + name), name + " has " + moveset);
        }
        helper.succeed();
    }
}
