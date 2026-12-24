package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A player's game raises or lowers a weapon's block. Shields go through vanilla's item use.
 *
 * @param number counts up with every raise, so that a late answer isn't taken for a newer one
 */
public record BlockMessage(int number, boolean up) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BlockMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "block"));

    static final StreamCodec<FriendlyByteBuf, BlockMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    BlockMessage::number,
                    ByteBufCodecs.BOOL,
                    BlockMessage::up,
                    BlockMessage::new);

    @Override
    public CustomPacketPayload.Type<BlockMessage> type() {
        return TYPE;
    }
}
