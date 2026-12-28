package io.github.virtuouz.slop.core.impl.choice;

import io.github.virtuouz.slop.core.SlopCore;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Choose one entry, or exchange it with its right neighbor. */
public record ChoiceRequest(
        int number,
        ResourceLocation provider,
        ResourceLocation entry,
        Optional<ResourceLocation> right)
        implements CustomPacketPayload {
    public static final Type<ChoiceRequest> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "choose"));
    public static final StreamCodec<ByteBuf, ChoiceRequest> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ChoiceRequest::number,
                    ResourceLocation.STREAM_CODEC,
                    ChoiceRequest::provider,
                    ResourceLocation.STREAM_CODEC,
                    ChoiceRequest::entry,
                    ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC),
                    ChoiceRequest::right,
                    ChoiceRequest::new);

    @Override
    public Type<ChoiceRequest> type() {
        return TYPE;
    }
}
