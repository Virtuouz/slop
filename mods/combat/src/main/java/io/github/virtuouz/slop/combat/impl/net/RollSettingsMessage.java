package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's roll settings, which a player's game needs to move by. Sent when joining and when
 * they change.
 */
public record RollSettingsMessage(float cost, int ticks, int restTicks, float distance)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RollSettingsMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "roll_settings"));

    static final StreamCodec<FriendlyByteBuf, RollSettingsMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT,
                    RollSettingsMessage::cost,
                    ByteBufCodecs.VAR_INT,
                    RollSettingsMessage::ticks,
                    ByteBufCodecs.VAR_INT,
                    RollSettingsMessage::restTicks,
                    ByteBufCodecs.FLOAT,
                    RollSettingsMessage::distance,
                    RollSettingsMessage::new);

    @Override
    public CustomPacketPayload.Type<RollSettingsMessage> type() {
        return TYPE;
    }
}
