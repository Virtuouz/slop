package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.BossTrims;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/** The trims of the bosses, which work as the game's own do, without Slop Armor. */
public final class BossTrimGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyTemplateTrimsArmorAndCanBeCopied(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        var patterns = level.registryAccess().registryOrThrow(Registries.TRIM_PATTERN);
        helper.assertTrue(BossTrims.all().size() == 6, BossTrims.all().size() + " templates");
        for (String boss : BossTrims.BOSSES) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("slop_bosses", boss);
            Item item =
                    level.registryAccess()
                            .registryOrThrow(Registries.ITEM)
                            .getOptional(BossTrims.template(boss))
                            .orElseThrow();
            ItemStack template = new ItemStack(item);
            helper.assertTrue(template.is(ItemTags.TRIM_TEMPLATES), boss + " isn't in the tag");

            var smithing =
                    new SmithingRecipeInput(
                            template,
                            new ItemStack(Items.IRON_CHESTPLATE),
                            new ItemStack(Items.GOLD_INGOT));
            ItemStack armor =
                    recipes.getRecipeFor(RecipeType.SMITHING, smithing, level)
                            .orElseThrow()
                            .value()
                            .assemble(smithing, level.registryAccess());
            ArmorTrim trim = armor.get(DataComponents.TRIM);
            helper.assertTrue(
                    trim != null && id.equals(patterns.getKey(trim.pattern().value())),
                    boss + " gives " + trim);

            ItemStack diamond = new ItemStack(Items.DIAMOND);
            List<ItemStack> grid = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                grid.add(diamond);
            }
            grid.set(1, template);
            grid.set(4, new ItemStack(Items.NETHERITE_INGOT));
            grid.set(7, ItemStack.EMPTY);
            var crafting = CraftingInput.of(3, 3, grid);
            ItemStack copies =
                    recipes.getRecipeFor(RecipeType.CRAFTING, crafting, level)
                            .orElseThrow()
                            .value()
                            .assemble(crafting, level.registryAccess());
            helper.assertTrue(
                    copies.is(item) && copies.getCount() == 2, boss + " copies to " + copies);
        }
        helper.succeed();
    }

    /** One in four, always with the same luck in this test. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theBagOfEachBossMayHoldItsTemplate(GameTestHelper helper) {
        var level = helper.getLevel();
        RandomSource random = RandomSource.create(211);
        for (String boss : BossTrims.BOSSES) {
            LootTable bag =
                    level.getServer()
                            .reloadableRegistries()
                            .getLootTable(
                                    ResourceKey.create(
                                            Registries.LOOT_TABLE,
                                            ResourceLocation.fromNamespaceAndPath(
                                                    "slop_bosses", "bags/" + boss)));
            Item template =
                    level.registryAccess()
                            .registryOrThrow(Registries.ITEM)
                            .getOptional(BossTrims.template(boss))
                            .orElseThrow();
            int found = 0;
            for (int i = 0; i < 400; i++) {
                LootParams params =
                        new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
                for (ItemStack stack : bag.getRandomItems(params, random)) {
                    if (stack.is(ItemTags.TRIM_TEMPLATES)) {
                        helper.assertTrue(
                                stack.is(template) && stack.getCount() == 1, boss + ": " + stack);
                        found++;
                    }
                }
            }
            helper.assertTrue(found > 70 && found < 130, boss + ": " + found + " of 400");
        }
        helper.succeed();
    }
}
