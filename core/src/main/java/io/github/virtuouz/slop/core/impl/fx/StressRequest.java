package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.SlopCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Sent only to the operator who asked. No results travel back. */
public record StressRequest(boolean stop) implements CustomPacketPayload {
    public static final Type<StressRequest> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "fx_stress"));
    public static final StreamCodec<FriendlyByteBuf, StressRequest> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, StressRequest::stop, StressRequest::new);

    @Override
    public Type<StressRequest> type() {
        return TYPE;
    }
}
