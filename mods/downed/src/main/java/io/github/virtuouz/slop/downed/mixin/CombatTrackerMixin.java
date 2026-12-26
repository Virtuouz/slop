package io.github.virtuouz.slop.downed.mixin;

import io.github.virtuouz.slop.downed.impl.Downs;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever bled out died of what brought them down, which the game has long forgotten. */
@Mixin(CombatTracker.class)
abstract class CombatTrackerMixin {
    @Shadow @Final private LivingEntity mob;

    @Inject(method = "getDeathMessage", at = @At("HEAD"), cancellable = true)
    private void slopDowned$message(CallbackInfoReturnable<Component> info) {
        Component message = Downs.lastWords(mob);
        if (message != null) {
            info.setReturnValue(message);
        }
    }
}
