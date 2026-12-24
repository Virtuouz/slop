package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class HandSwapPlayerMixin {
    @Shadow
    public abstract Inventory getInventory();

    // Straight from the lists: getSelected() is answered for the other hand too.
    @Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
    private void slop_combat$otherHand(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> info) {
        if (slot.getType() == EquipmentSlot.Type.HAND
                && HandSwap.isSwapped((Player) (Object) this)) {
            Inventory inventory = getInventory();
            info.setReturnValue(
                    slot == EquipmentSlot.MAINHAND
                            ? inventory.offhand.getFirst()
                            : inventory.items.get(inventory.selected));
        }
    }

    @ModifyVariable(method = "setItemSlot", at = @At("HEAD"), argsOnly = true)
    private EquipmentSlot slop_combat$strikingHand(EquipmentSlot slot) {
        return HandSwap.slot((Player) (Object) this, slot);
    }

    @Inject(method = "createAttributes", at = @At("RETURN"))
    private static void slop_combat$grip(CallbackInfoReturnable<AttributeSupplier.Builder> info) {
        info.getReturnValue().add(Dual.grip());
    }
}
