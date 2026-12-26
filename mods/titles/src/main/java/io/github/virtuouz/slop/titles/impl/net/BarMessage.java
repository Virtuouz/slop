package io.github.virtuouz.slop.titles.impl.net;

import io.github.virtuouz.slop.titles.api.BarInfo;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** More about the boss bar with this ID. */
public record BarMessage(UUID id, BarInfo info) implements CustomPacketPayload {
    public static final Type<BarMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("slop_titles", "bar"));

    private static final StreamCodec<RegistryFriendlyByteBuf, BarInfo> INFO =
            StreamCodec.composite(
                    ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC),
                    BarInfo::bar,
                    ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(20)),
                    BarInfo::notches,
                    ByteBufCodecs.optional(ByteBufCodecs.BOOL),
                    BarInfo::weak,
                    BarInfo::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, BarMessage> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC, BarMessage::id, INFO, BarMessage::info, BarMessage::new);

    @Override
    public Type<BarMessage> type() {
        return TYPE;
    }
}
