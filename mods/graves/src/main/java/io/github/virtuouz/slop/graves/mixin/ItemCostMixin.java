package io.github.virtuouz.slop.graves.mixin;

import io.github.virtuouz.slop.graves.impl.CompassItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemCost.class)
abstract class ItemCostMixin {
    /** A villager doesn't buy the compass to a grave. */
    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void slopGraves$compass(ItemStack stack, CallbackInfoReturnable<Boolean> info) {
        if (CompassItem.is(stack)) {
            info.setReturnValue(false);
        }
    }
}
