package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * All that a player's game may say about its own moves. It names no weapon, no move and nobody hit.
 *
 * @param number one more than the last message's, also if that was refused
 * @param held the movement keys, as {@code Steering.code} writes them
 */
public record InputMessage(int number, Kind kind, int held) implements CustomPacketPayload {
    public enum Kind {
        PRESS,
        RELEASE,
        /**
         * Held long enough for a heavy attack. The server counts the ticks since the press itself.
         */
        HOLD
    }

    public static final CustomPacketPayload.Type<InputMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_input"));

    public static final StreamCodec<FriendlyByteBuf, InputMessage> CODEC =
            StreamCodec.of(
                    (to, message) -> {
                        to.writeVarInt(message.number);
                        to.writeEnum(message.kind);
                        to.writeByte(message.held);
                    },
                    from ->
                            new InputMessage(
                                    from.readVarInt(), from.readEnum(Kind.class), from.readByte()));

    @Override
    public CustomPacketPayload.Type<InputMessage> type() {
        return TYPE;
    }
}
