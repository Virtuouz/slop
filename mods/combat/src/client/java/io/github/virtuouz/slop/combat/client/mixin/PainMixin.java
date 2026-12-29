package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.effect.Pain;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a move's blow does to somebody is seen and heard when the blade arrives. */
@Mixin(ClientPacketListener.class)
abstract class PainMixin {
    @Inject(
            method = "handleDamageEvent",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
                            shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_combat$flash(ClientboundDamageEventPacket packet, CallbackInfo info) {
        if (Pain.flash(packet)) {
            info.cancel();
        }
    }

    @Inject(
            method = "handleSoundEvent",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
                            shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_combat$cry(ClientboundSoundPacket packet, CallbackInfo info) {
        if (Pain.cry(packet)) {
            info.cancel();
        }
    }
}
