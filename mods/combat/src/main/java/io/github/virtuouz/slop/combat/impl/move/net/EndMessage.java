package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A move is over, or never began: then {@code action} is the one a player's game had begun by
 * itself.
 *
 * @param entity who
 * @param answered exact refused input for REFUSED, otherwise as in {@link RunMessage}
 */
public record EndMessage(int entity, int answered, int action, End end, Optional<Visit> visit)
        implements CustomPacketPayload {
    public EndMessage(int entity, int answered, int action, End end) {
        this(entity, answered, action, end, Optional.empty());
    }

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
                        to.writeOptional(message.visit, MoveHeader::writeVisit);
                    },
                    from ->
                            new EndMessage(
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readEnum(End.class),
                                    from.readOptional(MoveHeader::readVisit)));

    @Override
    public CustomPacketPayload.Type<EndMessage> type() {
        return TYPE;
    }
}
