package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.PacketEncoder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts the bytes of packets to players, before compression. */
@Mixin(PacketEncoder.class)
abstract class PerfPacketEncoderMixin {
    @Inject(
            method =
                    "encode(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;Lio/netty/buffer/ByteBuf;)V",
            at = @At("TAIL"))
    private void slopCore$count(
            ChannelHandlerContext context, Packet<?> packet, ByteBuf out, CallbackInfo info) {
        if (Recorder.on && packet.type().flow() == PacketFlow.CLIENTBOUND) {
            String mod =
                    packet instanceof ClientboundCustomPayloadPacket custom
                            ? custom.payload().type().id().getNamespace()
                            : "minecraft";
            Recorder.sent(mod, out.readableBytes());
        }
    }
}
