package io.github.virtuouz.slop.poi.mixin;

import io.github.virtuouz.slop.poi.world.Watch;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guards don't kill whom they hold, and captives don't start a fight through the bars. */
@Mixin(TargetingConditions.class)
public abstract class TargetingConditionsMixin {
    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void slop_poi$leaveCaptives(
            LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> result) {
        if (attacker != null && target != null && Watch.truce(attacker, target)) {
            result.setReturnValue(false);
        }
    }
}
