package io.github.virtuouz.slop.magic.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class MagicGemGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void booksAndWand(GameTestHelper h) {
        var found = new ItemStack(MagicItems.SPELL_BOOK);
        found.set(MagicItems.PAGES, List.of(ResourceLocation.parse("slop_magic:corpse_candle")));
        var access = h.getLevel().registryAccess();
        var tab = BenchTabs.all().get(Workbench.GEM_TAB);
        for (var stack :
                List.of(
                        found,
                        new ItemStack(MagicItems.SPELL_BOOK),
                        new ItemStack(MagicItems.WAND))) {
            var gem = GemItem.of(ResourceLocation.parse("slop_weapons:left_behind_shade"));
            var view = new BenchView(access, stack, ItemStack.EMPTY, gem, false);
            h.assertTrue(
                    Gems.slots(access, stack, 2) == 0 && !tab.isFor(view), "Already fits " + stack);
        }
        h.succeed();
    }
}
