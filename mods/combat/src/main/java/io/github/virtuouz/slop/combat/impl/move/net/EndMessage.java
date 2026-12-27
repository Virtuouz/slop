package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.End;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A move is over, or never began: then {@code action} is the one a player's game had begun by
 * itself.
 *
 * @param entity who
 * @param answered as in {@link RunMessage}
 */
public record EndMessage(int entity, int answered, int action, End end)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<EndMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_end"));

    public static final StreamCodec<FriendlyByteBuf, EndMessage> CODEC =
            StreamCodec.of(
                    (to, message) -> {
                        to.writeVarInt(message.entity);
                        to.writeVarInt(message.answered);
                        to.writeVarInt(message.action);
                        to.writeEnum(message.end);
                    },
                    from ->
                            new EndMessage(
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readEnum(End.class)));

    @Override
    public CustomPacketPayload.Type<EndMessage> type() {
        return TYPE;
    }
}
