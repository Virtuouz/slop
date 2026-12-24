package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class HandSwapLivingMixin {
    @WrapMethod(method = "getAttributeValue")
    private double slop_combat$strikingValue(
            Holder<Attribute> attribute, Operation<Double> original) {
        return (Object) this instanceof Player player && HandSwap.isSwapped(player)
                ? HandSwap.swappedValue(player, attribute)
                : original.call(attribute);
    }

    /** The other players and the owner have to see the right hand's weapon break. */
    @ModifyVariable(method = "onEquippedItemBroken", at = @At("HEAD"), argsOnly = true)
    private EquipmentSlot slop_combat$brokenHand(EquipmentSlot slot) {
        return (Object) this instanceof Player player ? HandSwap.slot(player, slot) : slot;
    }

    /** What the others are told to hold is what is really held. */
    @WrapMethod(method = "detectEquipmentUpdates")
    private void slop_combat$trueEquipment(Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call();
        } finally {
            HandSwap.resume(was);
        }
    }
}
