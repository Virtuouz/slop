package io.github.virtuouz.slop.downed.mixin;

import io.github.virtuouz.slop.core.api.combat.Downed;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    /** Neither food nor magic closes the wound: whoever is down has to be got up. */
    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void slopDowned$noHealing(float amount, CallbackInfo info) {
        if (Downed.is((LivingEntity) (Object) this)) {
            info.cancel();
        }
    }

    /** A totem helps before somebody goes down. On the ground it is an item like any other. */
    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void slopDowned$noTotem(DamageSource source, CallbackInfoReturnable<Boolean> info) {
        if (Downed.is((LivingEntity) (Object) this)) {
            info.setReturnValue(false);
        }
    }
}
