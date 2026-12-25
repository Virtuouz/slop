package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Grinding two items into one keeps the upper one's roll, so the lower one's would be lost. One
 * item alone only loses its enchantments, as vanilla does it.
 */
@Mixin(GrindstoneMenu.class)
public abstract class GrindstoneMenuMixin {
    @Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
    private void slopCore$keepRoll(
            ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> callback) {
        if (!top.isEmpty() && GearDraws.hasRoll(bottom)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
