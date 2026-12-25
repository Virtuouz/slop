package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.AnvilRerolls;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shift-clicking moves a copy of the anvil's result before anything hears that it was taken, so a
 * re-roll has to happen first.
 */
@Mixin(ItemCombinerMenu.class)
public abstract class AnvilQuickMoveMixin {
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void slopCore$roll(
            Player player, int slot, CallbackInfoReturnable<ItemStack> callback) {
        if ((Object) this instanceof AnvilMenu menu
                && !AnvilRerolls.beforeQuickMove(menu, player, slot)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
