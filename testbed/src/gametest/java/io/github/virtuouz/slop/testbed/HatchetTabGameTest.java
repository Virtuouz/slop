package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;

public final class HatchetTabGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void combatTab(GameTestHelper test) {
        var level = test.getLevel();
        CreativeModeTabs.tryRebuildTabContents(
                level.enabledFeatures(), false, level.registryAccess());
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.COMBAT);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:hatchet"));
        test.assertTrue(
                tab.getDisplayItems().stream().filter(stack -> stack.is(item)).count() == 1,
                "single hatchet entry");
        test.succeed();
    }
}
