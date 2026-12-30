package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One final answer per receipt. Number is the sender's channel-local number. A nonzero skip covers
 * missing graph numbers from skip through number - 1, without allocating one per gap. Sequence and
 * acknowledged count all channels together.
 */
public record CommandReply(
        MoveHeader header,
        long sequence,
        Command command,
        int number,
        int skip,
        long received,
        long dispatched,
        long generation,
        long equipment,
        int steering,
        int slot,
        float yaw,
        float pitch,
        Result result,
        String reason)
        implements CustomPacketPayload {
    public enum Command {
        PRESS,
        RELEASE,
        HOLD,
        ABILITY,
        GUARD_UP,
        GUARD_DOWN,
        ROLL,
        WIND_UP,
        LOWER,
        SWING,
        HITS,
        SWAP,
        AIM,
        STEER
    }

    public enum Result {
        ACCEPTED,
        REFUSED,
        STALE,
        CANCELED,
        SUPERSEDED,
        EXPIRED
    }

    public static final Type<CommandReply> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "command_reply"));
    public static final StreamCodec<FriendlyByteBuf, CommandReply> CODEC =
            StreamCodec.of(
                    (out, m) -> {
                        m.header.write(out);
                        out.writeVarLong(m.sequence);
                        out.writeEnum(m.command);
                        out.writeVarInt(m.number);
                        out.writeVarInt(m.skip);
                        out.writeVarLong(m.received);
                        out.writeVarLong(m.dispatched);
                        out.writeVarLong(m.generation);
                        out.writeVarLong(m.equipment);
                        out.writeByte(m.steering);
                        out.writeByte(m.slot);
                        out.writeFloat(m.yaw);
                        out.writeFloat(m.pitch);
                        out.writeEnum(m.result);
                        out.writeUtf(m.reason, 48);
                    },
                    in ->
                            new CommandReply(
                                    MoveHeader.read(in),
                                    in.readVarLong(),
                                    in.readEnum(Command.class),
                                    in.readVarInt(),
                                    in.readVarInt(),
                                    in.readVarLong(),
                                    in.readVarLong(),
                                    in.readVarLong(),
                                    in.readVarLong(),
                                    in.readByte(),
                                    in.readByte(),
                                    in.readFloat(),
                                    in.readFloat(),
                                    in.readEnum(Result.class),
                                    in.readUtf(48)));

    @Override
    public Type<CommandReply> type() {
        return TYPE;
    }
}
