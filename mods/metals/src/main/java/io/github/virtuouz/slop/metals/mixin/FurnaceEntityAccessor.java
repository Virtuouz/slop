package io.github.virtuouz.slop.metals.mixin;

import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game's furnace asks for one kind of recipe only. */
@Mixin(AbstractFurnaceBlockEntity.class)
public interface FurnaceEntityAccessor {
    @Mutable
    @Accessor("quickCheck")
    void slop_metals$setQuickCheck(
            RecipeManager.CachedCheck<SingleRecipeInput, ? extends AbstractCookingRecipe> check);
}
