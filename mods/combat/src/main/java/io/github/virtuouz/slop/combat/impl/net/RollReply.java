package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's answer to {@link RollMessage}.
 *
 * @param tired refused for lack of stamina
 */
public record RollReply(int number, boolean accepted, boolean tired)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RollReply> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "roll_reply"));

    static final StreamCodec<FriendlyByteBuf, RollReply> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    RollReply::number,
                    ByteBufCodecs.BOOL,
                    RollReply::accepted,
                    ByteBufCodecs.BOOL,
                    RollReply::tired,
                    RollReply::new);

    @Override
    public CustomPacketPayload.Type<RollReply> type() {
        return TYPE;
    }
}
