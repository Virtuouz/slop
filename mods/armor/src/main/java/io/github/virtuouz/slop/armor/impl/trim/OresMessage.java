package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * To whoever mined an ore: where there is more of it.
 *
 * @param from the one that was mined
 */
public record OresMessage(BlockPos from, List<BlockPos> ores) implements CustomPacketPayload {
    /** The most that one message can name. */
    public static final int MOST = 256;

    public static final CustomPacketPayload.Type<OresMessage> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("ores"));

    static final StreamCodec<RegistryFriendlyByteBuf, OresMessage> CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC,
                    OresMessage::from,
                    BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)),
                    OresMessage::ores,
                    OresMessage::new);

    @Override
    public CustomPacketPayload.Type<OresMessage> type() {
        return TYPE;
    }
}
