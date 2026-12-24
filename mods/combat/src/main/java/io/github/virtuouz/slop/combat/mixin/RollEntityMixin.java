package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.Rolls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What a hit does besides damage, kept off a rolling player: blasts, fire, frost and pushes. */
@Mixin(Entity.class)
abstract class RollEntityMixin {
    // A blast pushes even what it can't hurt.
    @Inject(method = "ignoreExplosion", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noBlast(Explosion explosion, CallbackInfoReturnable<Boolean> result) {
        if (Rolls.protects((Entity) (Object) this)) {
            result.setReturnValue(true);
        }
    }

    // Burning may go on, but nothing adds to it.
    @Inject(method = "setRemainingFireTicks", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noNewFire(int ticks, CallbackInfo info) {
        Entity self = (Entity) (Object) this;
        if (ticks > self.getRemainingFireTicks() && Rolls.protects(self)) {
            info.cancel();
        }
    }

    @Inject(method = "setTicksFrozen", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noNewFrost(int ticks, CallbackInfo info) {
        Entity self = (Entity) (Object) this;
        if (ticks > self.getTicksFrozen() && Rolls.protects(self)) {
            info.cancel();
        }
    }

    @Inject(method = "push(DDD)V", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noPush(double x, double y, double z, CallbackInfo info) {
        if (Rolls.protects((Entity) (Object) this)) {
            info.cancel();
        }
    }
}
