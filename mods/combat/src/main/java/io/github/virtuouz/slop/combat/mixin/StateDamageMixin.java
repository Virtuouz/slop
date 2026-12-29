package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.ability.States;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * States change damage here: first of all, on what the attack itself does, before a guard, armor,
 * absorption, gems and being downed look at it. For a body without a state, and whose attacker has
 * none, it is one look into a map that is nearly always empty.
 */
@Mixin(LivingEntity.class)
abstract class StateDamageMixin {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float slop_combat$states(float amount, DamageSource source) {
        LivingEntity self = (LivingEntity) (Object) this;
        return self.level().isClientSide() ? amount : States.scale(self, source, amount);
    }
}
