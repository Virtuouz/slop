package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The player pressed a bench's button. It names what was chosen, never an item, a price or a
 * result: those are the server's.
 *
 * @param breaks what the player saw would be lost
 */
public record ReworkPayload(
        int containerId, ResourceLocation tab, String row, Optional<ResourceLocation> breaks)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ReworkPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "rework"));
    static final StreamCodec<ByteBuf, ReworkPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ReworkPayload::containerId,
                    ResourceLocation.STREAM_CODEC,
                    ReworkPayload::tab,
                    ByteBufCodecs.stringUtf8(BenchRow.LONGEST_ID),
                    ReworkPayload::row,
                    ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC),
                    ReworkPayload::breaks,
                    ReworkPayload::new);

    @Override
    public CustomPacketPayload.Type<ReworkPayload> type() {
        return TYPE;
    }
}
