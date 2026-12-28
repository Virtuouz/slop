package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.mixin.FurnaceMenuAccessor;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Which furnace melts what. The recipes say it all: what has one only for a hotter furnace needs
 * that. See {@code docs/metals.md}.
 */
public final class Heat {
    private record Step(RecipeType<? extends AbstractCookingRecipe> melts, Block furnace) {}

    /** The coolest first. */
    private static final List<Step> STEPS =
            List.of(
                    new Step(RecipeType.SMELTING, Blocks.FURNACE),
                    new Step(RecipeType.BLASTING, Blocks.BLAST_FURNACE),
                    new Step(NetherFiring.TYPE, NetherFiredFurnace.BLOCK));

    private Heat() {}

    public static void register() {
        HeatGates.register();
        var furnace = SlopMetals.id("nether_fired_furnace");
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, furnace, NetherFiredFurnace.ENTITY);
        Registry.register(BuiltInRegistries.MENU, furnace, NetherFiredMenu.TYPE);
        var firing = SlopMetals.id("nether_firing");
        Registry.register(BuiltInRegistries.RECIPE_TYPE, firing, NetherFiring.TYPE);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, firing, NetherFiring.SERIALIZER);
        Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                SlopMetals.id("steel_blasting"),
                SteelMelting.SERIALIZER);
    }

    /** The furnace it takes, if what lies in this one is only too hard to melt for it. */
    public static Optional<Block> missing(AbstractFurnaceMenu menu, Level level) {
        return missing(
                ((FurnaceMenuAccessor) menu).slop_metals$recipeType(),
                menu.getSlot(AbstractFurnaceMenu.INGREDIENT_SLOT).getItem(),
                level);
    }

    static Optional<Block> missing(RecipeType<?> here, ItemStack input, Level level) {
        if (input.isEmpty()) {
            return Optional.empty();
        }
        boolean cooler = true;
        if (here == RecipeType.SMOKING) {
            // As hot as a furnace, but only for food.
            if (melts(RecipeType.SMOKING, input, level)) {
                return Optional.empty();
            }
            here = RecipeType.SMELTING;
        }
        for (Step step : STEPS) {
            if (step.melts == here) {
                cooler = false;
            }
            if (melts(step.melts, input, level)) {
                // What a cooler or this furnace melts has nothing to do with heat.
                return cooler || step.melts == here ? Optional.empty() : Optional.of(step.furnace);
            }
        }
        return Optional.empty();
    }

    private static boolean melts(
            RecipeType<? extends AbstractCookingRecipe> type, ItemStack input, Level level) {
        return level.getRecipeManager()
                .getRecipeFor(type, new SingleRecipeInput(input), level)
                .isPresent();
    }
}
