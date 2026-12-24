package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Code that goes to the inventory for the held item, not to the hands, is answered alike. */
@Mixin(Inventory.class)
abstract class HandSwapInventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = "getSelected", at = @At("HEAD"), cancellable = true)
    private void slop_combat$striking(CallbackInfoReturnable<ItemStack> info) {
        if (HandSwap.isSwapped(player)) {
            info.setReturnValue(((Inventory) (Object) this).offhand.getFirst());
        }
    }

    @ModifyVariable(
            method = {
                "getItem",
                "setItem",
                "removeItem(II)Lnet/minecraft/world/item/ItemStack;",
                "removeItemNoUpdate"
            },
            at = @At("HEAD"),
            ordinal = 0,
            argsOnly = true)
    private int slop_combat$strikingSlot(int slot) {
        return HandSwap.slot((Inventory) (Object) this, slot);
    }
}
