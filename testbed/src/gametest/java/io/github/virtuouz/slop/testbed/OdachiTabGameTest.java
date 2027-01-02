package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;

public final class OdachiTabGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void ironKatanaInCombat(GameTestHelper test) {
        var level = test.getLevel();
        CreativeModeTabs.tryRebuildTabContents(
                level.enabledFeatures(), false, level.registryAccess());
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.COMBAT);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:large_katana"));
        test.assertTrue(
                tab.getDisplayItems().stream().filter(stack -> stack.is(item)).count() == 1,
                "Expected one Large Katana in Combat");
        test.succeed();
    }
}
