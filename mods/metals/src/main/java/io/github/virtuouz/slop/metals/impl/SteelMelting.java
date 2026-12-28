package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCookingSerializer;

/** A blast furnace's recipe that takes as long as the settings say, and so as much more fuel. */
final class SteelMelting extends BlastingRecipe {
    static final RecipeSerializer<SteelMelting> SERIALIZER =
            new SimpleCookingSerializer<>(SteelMelting::new, 100) {
                @Override
                public MapCodec<SteelMelting> codec() {
                    // Only files. What a server sends to its players is right already.
                    return super.codec().xmap(SteelMelting::bySettings, Function.identity());
                }
            };

    SteelMelting(
            String group,
            CookingBookCategory category,
            Ingredient ingredient,
            ItemStack result,
            float experience,
            int time) {
        super(group, category, ingredient, result, experience, time);
    }

    private static SteelMelting bySettings(SteelMelting file) {
        MetalsConfig config = SlopMetals.CONFIG.get();
        return config.heatGates()
                ? new SteelMelting(
                        file.group,
                        file.category,
                        file.ingredient,
                        file.result,
                        file.experience,
                        config.steelSeconds() * 20)
                : file;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }
}
