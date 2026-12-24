package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.weapons.impl.Weapons;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Grinding two weapons into one keeps the upper one's roll, so the lower one's would be lost. */
@Mixin(GrindstoneMenu.class)
public abstract class GrindstoneMenuMixin {
    @Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
    private void slopWeapons$keepRoll(
            ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> callback) {
        if (!top.isEmpty() && Weapons.isRolled(bottom)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
