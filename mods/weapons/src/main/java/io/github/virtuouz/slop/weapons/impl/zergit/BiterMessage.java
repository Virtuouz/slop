package io.github.virtuouz.slop.weapons.impl.zergit;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** One giver's visible brood. A jump names its origin and a burst carries the spent count. */
public record BiterMessage(int body, UUID giver, int count, boolean fed, int from, int burst)
        implements CustomPacketPayload {
    public static final Type<BiterMessage> TYPE =
            new Type<>(ResourceLocation.parse("slop_weapons:biters"));
    static final StreamCodec<ByteBuf, BiterMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    BiterMessage::body,
                    UUIDUtil.STREAM_CODEC,
                    BiterMessage::giver,
                    ByteBufCodecs.VAR_INT,
                    BiterMessage::count,
                    ByteBufCodecs.BOOL,
                    BiterMessage::fed,
                    ByteBufCodecs.VAR_INT,
                    BiterMessage::from,
                    ByteBufCodecs.VAR_INT,
                    BiterMessage::burst,
                    BiterMessage::new);

    @Override
    public Type<BiterMessage> type() {
        return TYPE;
    }
}
