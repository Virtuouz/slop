package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.Rolls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Projectiles fly past a rolling player, instead of bouncing off or bursting on them. */
@Mixin(Projectile.class)
abstract class RollProjectileMixin {
    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void slop_combat$fliesPast(Entity target, CallbackInfoReturnable<Boolean> result) {
        if (Rolls.protects(target)) {
            Rolls.intercepted(target, "projectile");
            result.setReturnValue(false);
        }
    }
}
