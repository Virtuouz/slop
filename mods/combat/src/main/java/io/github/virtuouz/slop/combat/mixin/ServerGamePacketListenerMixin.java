package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.VanillaAttacks;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    @Inject(
            method = {"handleUseItem", "handleUseItemOn"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;ackBlockChangesUpTo(I)V",
                            shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_combat$noUse(CallbackInfo info) {
        if (Knockdown.active(player)) info.cancel();
    }

    @Inject(
            method = "handlePlayerAction",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"),
            cancellable = true)
    private void slop_combat$noMining(ServerboundPlayerActionPacket packet, CallbackInfo info) {
        if (!Knockdown.active(player)) return;
        switch (packet.getAction()) {
            case START_DESTROY_BLOCK, STOP_DESTROY_BLOCK -> {
                player.connection.ackBlockChangesUpTo(packet.getSequence());
                info.cancel();
            }
            default -> {}
        }
    }

    // After the move to the server's thread.
    @Inject(
            method = "handleInteract",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"),
            cancellable = true)
    private void slop_combat$weaponsAttackThroughTheEngine(
            ServerboundInteractPacket packet, CallbackInfo info) {
        if (Knockdown.active(player) || VanillaAttacks.refused(player, packet)) {
            info.cancel();
        }
    }
}
