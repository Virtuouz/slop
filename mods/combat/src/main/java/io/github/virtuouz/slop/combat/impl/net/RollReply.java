package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's answer to {@link RollMessage}.
 *
 * @param tired refused for lack of stamina
 */
public record RollReply(
        int number,
        boolean accepted,
        boolean tired,
        int ticks,
        int cooldown,
        boolean authored,
        int recovery,
        String comparison)
        implements CustomPacketPayload {
    public RollReply(int number, boolean accepted, boolean tired) {
        this(number, accepted, tired, 0, 0, false, 0, "");
    }

    public static final CustomPacketPayload.Type<RollReply> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "roll_reply"));

    static final StreamCodec<FriendlyByteBuf, RollReply> CODEC =
            StreamCodec.of(
                    (out, reply) -> {
                        out.writeVarInt(reply.number);
                        out.writeBoolean(reply.accepted);
                        out.writeBoolean(reply.tired);
                        if (reply.accepted) {
                            out.writeVarInt(reply.ticks);
                            out.writeVarInt(reply.cooldown);
                            out.writeBoolean(reply.authored);
                            out.writeVarInt(reply.recovery);
                            out.writeUtf(reply.comparison, 256);
                        }
                    },
                    in -> {
                        int number = in.readVarInt();
                        boolean accepted = in.readBoolean();
                        boolean tired = in.readBoolean();
                        return accepted
                                ? new RollReply(
                                        number,
                                        true,
                                        tired,
                                        in.readVarInt(),
                                        in.readVarInt(),
                                        in.readBoolean(),
                                        in.readVarInt(),
                                        in.readUtf(256))
                                : new RollReply(number, false, tired);
                    });

    @Override
    public CustomPacketPayload.Type<RollReply> type() {
        return TYPE;
    }
}
