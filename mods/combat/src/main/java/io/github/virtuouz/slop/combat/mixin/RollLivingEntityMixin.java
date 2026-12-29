package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.ability.States;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No harmful effects, potion clouds or knockback while a roll protects, and no knockback for a body
 * that a state makes steady.
 */
@Mixin(LivingEntity.class)
abstract class RollLivingEntityMixin {
    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noHarmfulEffects(
            MobEffectInstance effect, CallbackInfoReturnable<Boolean> result) {
        if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                && Rolls.protects((LivingEntity) (Object) this)) {
            result.setReturnValue(false);
        }
    }

    // A cloud notes whom it has reached before it gives its effects, and then waits a while. Passed
    // over altogether, it gets them as soon as the protection ends.
    @Inject(method = "isAffectedByPotions", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noPotions(CallbackInfoReturnable<Boolean> result) {
        if (Rolls.protects((LivingEntity) (Object) this)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noKnockback(double strength, double x, double z, CallbackInfo info) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Rolls.protects(self) || !self.level().isClientSide() && States.steady(self)) {
            info.cancel();
        }
    }
}
