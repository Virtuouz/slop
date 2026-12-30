package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.hit.Strike;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every hit pushes a little. Several blows push together as far as one swing does. */
@Mixin(LivingEntity.class)
abstract class StrikePushMixin {
    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void slop_combat$push(
            LivingEntity self,
            double strength,
            double x,
            double z,
            Operation<Void> original,
            @Local(argsOnly = true) DamageSource source) {
        Strike strike = PlayerStrikes.now(source.getDirectEntity());
        boolean blow = strike != null && strike.deals(source);
        original.call(self, blow ? strength * strike.push() : strength, x, z);
    }
}
