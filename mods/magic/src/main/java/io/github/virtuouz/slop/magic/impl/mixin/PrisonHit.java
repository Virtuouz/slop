package io.github.virtuouz.slop.magic.impl.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.magic.impl.cast.Prison;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class PrisonHit {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float slop_magic$critical(float damage, @Local(argsOnly = true) DamageSource source) {
        if (source.getEntity() == null && source.getDirectEntity() == null) return damage;
        return Prison.critical((LivingEntity) (Object) this, damage);
    }
}
