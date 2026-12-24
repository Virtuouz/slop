package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientBlocks;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
    /** No shield goes up during a roll. A held use key raises it right after. */
    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void slop_combat$noShieldInARoll(
            Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        if (ClientBlocks.shieldWaits(player.getItemInHand(hand))) {
            result.setReturnValue(InteractionResult.PASS);
        }
    }
}
