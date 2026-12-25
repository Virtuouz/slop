package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessed;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The body is elsewhere in the world's eyes: nothing aims at, bumps into or splashes a player. */
@Mixin(LivingEntity.class)
abstract class PossessedLivingMixin {
    @Inject(
            method = {
                "isPickable",
                "isPushable",
                "canBeSeenByAnyone",
                "isAffectedByPotions",
                // Else a portal the body stands by would take the player's own self.
                "canUsePortal"
            },
            at = @At("HEAD"),
            cancellable = true)
    private void slop_bosses$gone(CallbackInfoReturnable<Boolean> info) {
        if (Possessed.is(this)) {
            info.setReturnValue(false);
        }
    }

    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$pushes(CallbackInfo info) {
        if (Possessed.is(this)) {
            info.cancel();
        }
    }
}
