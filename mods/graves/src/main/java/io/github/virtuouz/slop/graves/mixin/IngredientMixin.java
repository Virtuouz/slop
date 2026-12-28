package io.github.virtuouz.slop.graves.mixin;

import io.github.virtuouz.slop.graves.impl.CompassItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Ingredient.class)
abstract class IngredientMixin {
    /** The compass to a grave is no material: no recipe uses it up. */
    @Inject(
            method = "test(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void slopGraves$compass(ItemStack stack, CallbackInfoReturnable<Boolean> info) {
        if (stack != null && CompassItem.is(stack)) {
            info.setReturnValue(false);
        }
    }
}
