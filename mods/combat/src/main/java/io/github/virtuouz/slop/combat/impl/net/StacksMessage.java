package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * What a player's full combos have earned. Sent when it changes, but not when it runs out.
 *
 * @param weapon the moveset it counts for
 * @param stacks how many, or 0 if they are gone
 * @param most how many there can be
 * @param ticks how long they last
 */
public record StacksMessage(ResourceLocation weapon, int stacks, int most, int ticks)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StacksMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "stacks"));

    static final StreamCodec<FriendlyByteBuf, StacksMessage> CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC,
                    StacksMessage::weapon,
                    ByteBufCodecs.VAR_INT,
                    StacksMessage::stacks,
                    ByteBufCodecs.VAR_INT,
                    StacksMessage::most,
                    ByteBufCodecs.VAR_INT,
                    StacksMessage::ticks,
                    StacksMessage::new);

    @Override
    public CustomPacketPayload.Type<StacksMessage> type() {
        return TYPE;
    }
}
