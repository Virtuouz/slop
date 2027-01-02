package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

public final class MaceItemGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void ironMaceInCombatTab(GameTestHelper test) {
        var level = test.getLevel();
        var tab =
                BuiltInRegistries.CREATIVE_MODE_TAB.get(
                        ResourceLocation.withDefaultNamespace("combat"));
        tab.buildContents(
                new CreativeModeTab.ItemDisplayParameters(
                        level.enabledFeatures(), false, level.registryAccess()));
        var mace = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:mace"));
        test.assertTrue(
                tab.getDisplayItems().stream().filter(stack -> stack.is(mace)).count() == 1,
                "Expected one iron mace in Combat");
        test.succeed();
    }
}
