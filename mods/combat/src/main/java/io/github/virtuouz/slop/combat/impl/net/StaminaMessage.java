package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The player's stamina, for their bar, and the server's settings their game needs with it. Sent
 * whenever one of them changes.
 *
 * @param heavyCost what a heavy attack costs
 * @param holdTicks how long the attack key is held for a heavy attack
 */
public record StaminaMessage(float stamina, float max, float heavyCost, int holdTicks)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StaminaMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "stamina"));

    static final StreamCodec<FriendlyByteBuf, StaminaMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT,
                    StaminaMessage::stamina,
                    ByteBufCodecs.FLOAT,
                    StaminaMessage::max,
                    ByteBufCodecs.FLOAT,
                    StaminaMessage::heavyCost,
                    ByteBufCodecs.VAR_INT,
                    StaminaMessage::holdTicks,
                    StaminaMessage::new);

    @Override
    public CustomPacketPayload.Type<StaminaMessage> type() {
        return TYPE;
    }
}
