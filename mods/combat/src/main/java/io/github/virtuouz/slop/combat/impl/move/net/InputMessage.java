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
 * @param slot with {@link Kind#ABILITY}: which of the weapon's abilities, from 1. STEER carries 1
 *     while attacking during a dodge. Otherwise 0
 */
public record InputMessage(int number, Kind kind, int held, int slot)
        implements CustomPacketPayload {
    public enum Kind {
        PRESS,
        RELEASE,
        /**
         * Held long enough for a heavy attack. The server counts the ticks since the press itself.
         */
        HOLD,
        /** A key of an ability. It names the key, never the ability. */
        ABILITY,
        STEER
    }

    /** A word about the attack key. */
    public InputMessage(int number, Kind kind, int held) {
        this(number, kind, held, 0);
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
                        to.writeByte(message.slot);
                    },
                    from ->
                            new InputMessage(
                                    from.readVarInt(),
                                    from.readEnum(Kind.class),
                                    from.readByte(),
                                    from.readByte()));

    @Override
    public CustomPacketPayload.Type<InputMessage> type() {
        return TYPE;
    }
}
