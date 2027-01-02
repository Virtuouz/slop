package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.client.ClientBlocks;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void slop_combat$cannotStrike(CallbackInfoReturnable<Boolean> info) {
        var body = ((Minecraft) (Object) this).player;
        if (body != null && Knockdown.active(body)) info.setReturnValue(false);
    }

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void slop_combat$guard(CallbackInfo info) {
        var game = (Minecraft) (Object) this;
        ClientBlocks.beforeUse(game);
        // Vanilla consumes attack clicks without attacking during item use.
        if (game.player != null
                && game.screen == null
                && ShieldRules.braced(game.player)
                && game.options.keyAttack.consumeClick()) OwnMove.shieldAttack(game.player);
    }

    @WrapOperation(
            method = "handleKeybinds",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
    private void slop_combat$keepShield(
            MultiPlayerGameMode mode, Player player, Operation<Void> original) {
        if (!(player instanceof LocalPlayer local && ClientBlocks.holdingShield(local)))
            original.call(mode, player);
    }

    /** While a weapon blocks, the held use key does nothing else, as with a raised shield. */
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void slop_combat$blocking(CallbackInfo info) {
        var body = ((Minecraft) (Object) this).player;
        if (ClientBlocks.isUp() || body != null && Knockdown.active(body)) {
            info.cancel();
        }
    }

    // Only reached when nothing took the click: the doors, trades and items all return early.
    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void slop_combat$block(CallbackInfo info) {
        ClientBlocks.raise((Minecraft) (Object) this);
    }
}
