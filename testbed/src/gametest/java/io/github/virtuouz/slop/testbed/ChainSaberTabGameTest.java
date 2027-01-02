package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

public final class ChainSaberTabGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void combatTab(GameTestHelper test) {
        var level = test.getLevel();
        CreativeModeTabs.tryRebuildTabContents(
                level.enabledFeatures(), false, level.registryAccess());
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.COMBAT);
        var saber =
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_weapons:chain_saber")));
        test.assertTrue(!saber.isEmpty() && tab.contains(saber), "Missing plain chain saber");
        test.succeed();
    }
}
