package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.effect.Moves;
import io.github.virtuouz.slop.armor.impl.shell.Families;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hears how much health a hit took. The event after the damage only knows it before armor. */
@Mixin(CombatTracker.class)
public abstract class CombatTrackerMixin {
    @Shadow @Final private LivingEntity mob;

    @Inject(method = "recordDamage", at = @At("HEAD"))
    private void slopArmor$lost(DamageSource source, float amount, CallbackInfo callback) {
        Moves.lost(mob, amount);
        Families.lost(mob, amount);
    }
}
