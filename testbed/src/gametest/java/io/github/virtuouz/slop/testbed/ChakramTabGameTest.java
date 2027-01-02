package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;

public final class ChakramTabGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void combatTabOffersOneChakram(GameTestHelper test) {
        var level = test.getLevel();
        CreativeModeTabs.tryRebuildTabContents(
                level.enabledFeatures(), false, level.registryAccess());
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.COMBAT);
        var ring = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:chakram"));
        test.assertTrue(ring != Items.AIR, "Missing chakram");
        test.assertTrue(
                tab.getDisplayItems().stream().filter(stack -> stack.is(ring)).count() == 1,
                "Expected one chakram in Combat");
        test.succeed();
    }
}
