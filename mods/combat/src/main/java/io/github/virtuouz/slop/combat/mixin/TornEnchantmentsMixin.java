package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.weapon.Torn;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(net.minecraft.world.item.enchantment.EnchantmentHelper.class)
abstract class TornEnchantmentsMixin {
    @WrapOperation(
            method = "runIterationOnEquipment",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack effective(
            LivingEntity body, EquipmentSlot slot, Operation<ItemStack> get) {
        return Torn.inactive(body, slot) ? ItemStack.EMPTY : get.call(body, slot);
    }
}
