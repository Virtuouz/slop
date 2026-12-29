package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.weapons.impl.TwoHanded;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A totem in the off hand of a two-handed weapon doesn't count. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float slopWeapons$weaken(float amount, DamageSource source) {
        return Zergit.outgoing(source, amount);
    }

    @WrapOperation(
            method = "checkTotemDeathProtection",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack slopWeapons$noOffHand(
            LivingEntity entity, InteractionHand hand, Operation<ItemStack> original) {
        return hand == InteractionHand.OFF_HAND && TwoHanded.blocksOffHand(entity)
                ? ItemStack.EMPTY
                : original.call(entity, hand);
    }
}
