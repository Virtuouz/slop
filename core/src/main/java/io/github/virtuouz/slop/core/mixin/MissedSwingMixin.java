package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A swing at nothing. The player's game only says that the arm moves, which it also does after
 * using something, so a swing that comes right after that is none.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class MissedSwingMixin {
    // Longer than the pause between two blocks while mining goes on.
    @Unique private static final int AFTER_USE = 6;

    @Unique private int slopCore$usedAt = -AFTER_USE;

    @Shadow public ServerPlayer player;

    // After the move to the server's thread.
    @Inject(
            method = {"handleUseItemOn", "handleUseItem", "handlePlayerAction", "handleInteract"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"))
    private void slopCore$used(CallbackInfo info) {
        slopCore$usedAt = player.server.getTickCount();
    }

    @Inject(
            method = "handleAnimate",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"))
    private void slopCore$swung(ServerboundSwingPacket packet, CallbackInfo info) {
        if (packet.getHand() == InteractionHand.MAIN_HAND
                && player.server.getTickCount() - slopCore$usedAt >= AFTER_USE
                && !((GameModeAccessor) player.gameMode).slopCore$mining()
                && player.isAlive()
                && !player.isSpectator()) {
            ActiveGems.attacked(player);
        }
    }
}
