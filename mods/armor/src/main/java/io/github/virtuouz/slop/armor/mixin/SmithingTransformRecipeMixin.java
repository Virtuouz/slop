package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.impl.Armor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The new material is known only after the recipe has copied the old item's components. */
@Mixin(SmithingTransformRecipe.class)
public abstract class SmithingTransformRecipeMixin {
    @ModifyReturnValue(
            method =
                    "assemble(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"))
    private ItemStack slopArmor$upgrade(ItemStack result) {
        Armor.upgraded(result);
        return result;
    }
}
