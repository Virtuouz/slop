package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A mob whose stagger bar stopped it: it can't act, and takes more. One that a heavy blow
 * interrupted only can't act for a moment. Nothing is set on the mob, so nothing is saved with it.
 */
@Mixin(LivingEntity.class)
public abstract class StaggeredMixin {
    // Asked here, as some mobs answer the question themselves.
    @ModifyExpressionValue(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;isImmobile()Z"))
    private boolean slop_combat$stunned(boolean immobile) {
        return immobile
                || StaggerBars.stunned((LivingEntity) (Object) this)
                || StaggerBars.interrupted((LivingEntity) (Object) this);
    }

    @ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
    private float slop_combat$exposed(float amount, DamageSource source) {
        return StaggerBars.stunned((LivingEntity) (Object) this)
                ? (float) (amount * CombatConfig.get().stagger().stunDamage())
                : amount;
    }
}
