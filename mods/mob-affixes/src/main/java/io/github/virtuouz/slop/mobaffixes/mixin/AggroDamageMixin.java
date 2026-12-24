package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class AggroDamageMixin {
    /** Fabric's event gives damage before armor. This is the health that was really lost. */
    @WrapMethod(method = "actuallyHurt")
    private void slop_mob_affixes$measureDamage(
            DamageSource source, float amount, Operation<Void> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        float before = self.getHealth() + self.getAbsorptionAmount();
        original.call(source, amount);
        if (self instanceof Mob mob && !mob.level().isClientSide) {
            Aggro.lost(mob, source, before - self.getHealth() - self.getAbsorptionAmount());
        }
    }

    /** Poison and wither damage don't say who caused them. */
    @ModifyReturnValue(
            method =
                    "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("RETURN"))
    private boolean slop_mob_affixes$rememberWhoseEffect(
            boolean added, MobEffectInstance effect, Entity by) {
        if (added && (Object) this instanceof Mob mob && !mob.level().isClientSide) {
            Aggro.afflicted(mob, effect, by);
        }
        return added;
    }
}
