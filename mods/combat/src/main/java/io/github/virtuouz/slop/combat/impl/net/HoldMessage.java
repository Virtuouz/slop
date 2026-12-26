package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Someone draws back for a heavy attack, or lets it be. A player's game tells the server, which
 * tells the players nearby. Only for the looks: the attack itself is asked for when it begins.
 *
 * @param entity who. The server doesn't read it
 * @param down whether the attack is being held
 */
public record HoldMessage(int entity, boolean down) implements CustomPacketPayload {
    /** A key held this long is no tap any more, and worth telling the others. */
    public static final int AFTER = 4;

    public static final CustomPacketPayload.Type<HoldMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "hold"));

    static final StreamCodec<FriendlyByteBuf, HoldMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    HoldMessage::entity,
                    ByteBufCodecs.BOOL,
                    HoldMessage::down,
                    HoldMessage::new);

    @Override
    public CustomPacketPayload.Type<HoldMessage> type() {
        return TYPE;
    }
}
