package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's answer to {@link AttackMessage}.
 *
 * @param step the attack's place in the combo, from 0, if accepted
 * @param length how long the swing takes in ticks, if accepted
 * @param tired refused for lack of stamina
 */
public record SwingReply(int number, boolean accepted, int step, float length, boolean tired)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SwingReply> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "swing_reply"));

    static final StreamCodec<FriendlyByteBuf, SwingReply> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    SwingReply::number,
                    ByteBufCodecs.BOOL,
                    SwingReply::accepted,
                    ByteBufCodecs.VAR_INT,
                    SwingReply::step,
                    ByteBufCodecs.FLOAT,
                    SwingReply::length,
                    ByteBufCodecs.BOOL,
                    SwingReply::tired,
                    SwingReply::new);

    @Override
    public CustomPacketPayload.Type<SwingReply> type() {
        return TYPE;
    }
}
