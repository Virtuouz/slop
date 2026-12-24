package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** Being hurt or dying within one's own hit, as by thorns, is no part of the hit. */
@Mixin(ServerPlayer.class)
abstract class HandSwapServerPlayerMixin {
    @WrapMethod(method = "hurt")
    private boolean slop_combat$hurtWithTrueHands(
            DamageSource source, float amount, Operation<Boolean> original) {
        Player was = HandSwap.pause();
        try {
            return original.call(source, amount);
        } finally {
            HandSwap.resume(was);
        }
    }

    @WrapMethod(method = "die")
    private void slop_combat$dieWithTrueHands(DamageSource source, Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call(source);
        } finally {
            HandSwap.resume(was);
        }
    }
}
