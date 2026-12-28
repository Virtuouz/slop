package io.github.virtuouz.slop.metals.impl;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCookingSerializer;

/** What only a Nether-fired furnace melts. Its files look like those of the game's furnaces. */
public final class NetherFiring extends AbstractCookingRecipe {
    public static final RecipeType<NetherFiring> TYPE =
            new RecipeType<>() {
                @Override
                public String toString() {
                    return "slop_metals:nether_firing";
                }
            };
    static final RecipeSerializer<NetherFiring> SERIALIZER =
            new SimpleCookingSerializer<>(NetherFiring::new, 200);

    NetherFiring(
            String group,
            CookingBookCategory category,
            Ingredient ingredient,
            ItemStack result,
            float experience,
            int time) {
        super(TYPE, group, category, ingredient, result, experience, time);
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(NetherFiredFurnace.BLOCK);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }
}
