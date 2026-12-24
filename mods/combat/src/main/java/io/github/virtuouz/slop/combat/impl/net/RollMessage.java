package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A player's game asks to roll.
 *
 * @param number counts up with every roll, so that the answer can be told apart
 * @param x the direction in the world, with {@code z}
 */
public record RollMessage(int number, float x, float z) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RollMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "roll"));

    static final StreamCodec<FriendlyByteBuf, RollMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    RollMessage::number,
                    ByteBufCodecs.FLOAT,
                    RollMessage::x,
                    ByteBufCodecs.FLOAT,
                    RollMessage::z,
                    RollMessage::new);

    @Override
    public CustomPacketPayload.Type<RollMessage> type() {
        return TYPE;
    }
}
