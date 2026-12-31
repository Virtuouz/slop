package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class LeapMixin {
    // Both carried steps and ordinary movement packets can finish a plunge.
    @Inject(method = "doCheckFallDamage", at = @At("HEAD"))
    private void slop_combat$landing(
            double x, double y, double z, boolean ground, CallbackInfo info) {
        Walk.fall((ServerPlayer) (Object) this, ground);
    }
}
