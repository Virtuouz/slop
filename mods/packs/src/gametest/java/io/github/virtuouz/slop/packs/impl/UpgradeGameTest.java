package io.github.virtuouz.slop.packs.impl;

import io.github.virtuouz.slop.packs.SlopPacks;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Each pack is made only from the empty one before it. */
public final class UpgradeGameTest implements FabricGameTest {
    /** The grid of this recipe, filled with the first thing that fits, and this pack. */
    private static CraftingInput grid(PackUpgrade recipe, ItemStack pack) {
        List<ItemStack> items = new ArrayList<>();
        recipe.getIngredients()
                .forEach(ingredient ->
                        items.add(
                                ingredient.isEmpty()
                                        ? ItemStack.EMPTY
                                        : ingredient.test(pack)
                                                ? pack
                                                : ingredient.getItems()[0].copy()));
        return CraftingInput.of(3, 3, items);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void chain(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        int found = 0;
        for (PackKind kind : PackKind.ALL.subList(1, 6)) {
            ItemStack before = Party.pack(PackKind.ALL.get(kind.ordinal() - 1));
            before.set(DataComponents.CUSTOM_NAME, Component.literal("Mule"));
            for (var holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
                if (!(holder.value() instanceof PackUpgrade recipe)
                        || !recipe.getResultItem(level.registryAccess())
                                .is(PackItems.item(kind))) {
                    continue;
                }
                found++;
                CraftingInput empty = grid(recipe, before);
                helper.assertTrue(recipe.matches(empty, level), "No " + kind);
                ItemStack made = recipe.assemble(empty, level.registryAccess());
                helper.assertTrue(made.is(PackItems.item(kind)), "Made " + made);
                helper.assertTrue(
                        made.getHoverName().getString().equals("Mule"), "The name is lost");

                ItemStack full = before.copy();
                full.set(
                        PackItems.CONTENTS,
                        PackContents.of(
                                List.of(new ItemStack(Items.APPLE)), java.util.Map.of()));
                CraftingInput refused = grid(recipe, full);
                helper.assertTrue(
                        recipes.getRecipeFor(RecipeType.CRAFTING, refused, level).isEmpty(),
                        "A full one was taken for " + kind);
                helper.assertTrue(recipe.refuses(refused), "No reason is given");
                helper.assertTrue(!recipe.refuses(empty), "A reason without a need");

                for (PackKind other : PackKind.ALL) {
                    if (other.ordinal() != kind.ordinal() - 1) {
                        List<ItemStack> wrong = new ArrayList<>(empty.items());
                        wrong.replaceAll(item ->
                                item.getItem() instanceof PackItem ? Party.pack(other) : item);
                        helper.assertTrue(
                                !recipe.matches(CraftingInput.of(3, 3, wrong), level),
                                kind + " from " + other);
                    }
                }
            }
        }
        helper.assertTrue(found == 5, found + " recipes instead of one for each step");
        helper.succeed();
    }

    /** No mod with steel is here, so its step takes what steel is made of. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutSteel(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        helper.assertTrue(
                recipes.byKey(SlopPacks.id("steel_pack_without_steel")).isPresent(), "No way");
        helper.assertTrue(recipes.byKey(SlopPacks.id("steel_pack")).isEmpty(), "Needs steel");
        helper.succeed();
    }
}
