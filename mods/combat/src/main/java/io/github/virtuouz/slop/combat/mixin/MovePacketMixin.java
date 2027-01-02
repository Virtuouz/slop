package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** While a move's step carries a player, the server moves them and not their own game. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class MovePacketMixin {
    @Shadow public ServerPlayer player;

    // After the move to the server's thread.
    @ModifyVariable(
            method = "handleMovePlayer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                            shift = At.Shift.AFTER),
            argsOnly = true)
    private ServerboundMovePlayerPacket slop_combat$steps(ServerboundMovePlayerPacket packet) {
        if (Knockdown.active(player))
            return new ServerboundMovePlayerPacket.Rot(
                    packet.getYRot(player.getYRot()),
                    packet.getXRot(player.getXRot()),
                    player.onGround());
        return Walk.hears(player, packet);
    }
}
