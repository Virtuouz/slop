package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server says that a weapon's block is down: refused, ended or broken.
 *
 * @param number the raise it answers
 * @param brokenTicks how long the guard stays broken, or 0
 */
public record GuardMessage(int number, int brokenTicks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GuardMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "guard"));

    static final StreamCodec<FriendlyByteBuf, GuardMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    GuardMessage::number,
                    ByteBufCodecs.VAR_INT,
                    GuardMessage::brokenTicks,
                    GuardMessage::new);

    @Override
    public CustomPacketPayload.Type<GuardMessage> type() {
        return TYPE;
    }
}
