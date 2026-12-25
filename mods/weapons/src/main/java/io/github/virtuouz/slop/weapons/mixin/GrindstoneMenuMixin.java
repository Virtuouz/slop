package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Grinding two weapons into one keeps the upper one's roll, so the lower one's would be lost. One
 * weapon alone only loses its enchantments, as vanilla does it.
 */
@Mixin(GrindstoneMenu.class)
public abstract class GrindstoneMenuMixin {
    @Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
    private void slopWeapons$keepRoll(
            ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> callback) {
        boolean own = top.getItem() instanceof WeaponItem || bottom.getItem() instanceof WeaponItem;
        if (!top.isEmpty() && (Weapons.isRolled(bottom) || own && !bottom.isEmpty())) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
