package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * The recipes that put the new metals into old things, without our other mods. What they make and
 * that no metal comes back is in the testbed, where all recipes are loaded.
 */
public final class OldRecipesGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void theSettingSwitchesTheNewRecipesOff(GameTestHelper helper) {
        // The two benches need their mods, so they aren't among these.
        long with = count(HeatGameTest.recipes(helper, MetalsConfig.DEFAULT));
        helper.assertTrue(with == 27, "New recipes with the setting on: " + with);
        long without =
                count(
                        HeatGameTest.recipes(
                                helper, new MetalsConfig(true, true, 40, 240, true, true, false)));
        helper.assertTrue(without == 0, "New recipes with the setting off: " + without);
        helper.succeed();
    }

    private static long count(RecipeManager recipes) {
        return recipes.getRecipeIds()
                .filter(id -> id.getNamespace().equals(SlopMetals.MOD_ID))
                .filter(id -> id.getPath().matches(".*_from_(workshop_metal|silver|steel)"))
                .count();
    }
}
