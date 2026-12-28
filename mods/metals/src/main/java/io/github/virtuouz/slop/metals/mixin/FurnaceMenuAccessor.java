package io.github.virtuouz.slop.metals.mixin;

import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractFurnaceMenu.class)
public interface FurnaceMenuAccessor {
    @Accessor("recipeType")
    RecipeType<? extends AbstractCookingRecipe> slop_metals$recipeType();
}
