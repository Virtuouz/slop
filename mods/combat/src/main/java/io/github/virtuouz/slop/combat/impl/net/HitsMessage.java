package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Which entities a swing hit, as the player's game saw it. Only a suggestion.
 *
 * @param number the swing's number
 * @param entities entity IDs, the one under the crosshair first
 */
public record HitsMessage(int number, List<Integer> entities) implements CustomPacketPayload {
    /** More than the enemies a swing may hit, since one enemy can be made of several parts. */
    public static final int MOST = 64;

    public static final CustomPacketPayload.Type<HitsMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "hits"));

    static final StreamCodec<FriendlyByteBuf, HitsMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    HitsMessage::number,
                    ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MOST)),
                    HitsMessage::entities,
                    HitsMessage::new);

    @Override
    public CustomPacketPayload.Type<HitsMessage> type() {
        return TYPE;
    }
}
