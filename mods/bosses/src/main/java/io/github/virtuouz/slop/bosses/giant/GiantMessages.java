package io.github.virtuouz.slop.bosses.giant;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.netty.handler.codec.DecoderException;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What players' games are told of the giant. Everyone in the dimension is told. */
public final class GiantMessages {
    @Nullable private static volatile BiConsumer<ServerPlayer, CustomPacketPayload> listener;

    private GiantMessages() {}

    /**
     * How she moves from now on, whole.
     *
     * @param middle where the middle of her island is
     * @param shock how far around her fist its shock reaches, for the mark on the ground
     */
    public record Moves(UUID giant, Vec3 middle, float shock, GiantMotion motion)
            implements CustomPacketPayload {
        public static final Type<Moves> TYPE = new Type<>(SlopBosses.id("giant_moves"));
        static final StreamCodec<RegistryFriendlyByteBuf, Moves> CODEC =
                StreamCodec.of(Moves::write, Moves::read);

        private static void write(RegistryFriendlyByteBuf buf, Moves m) {
            UUIDUtil.STREAM_CODEC.encode(buf, m.giant);
            buf.writeVec3(m.middle);
            buf.writeFloat(m.shock);
            GiantMotion motion = m.motion;
            buf.writeEnum(motion.move());
            buf.writeByte(motion.side());
            buf.writeFloat(motion.age());
            buf.writeFloat(motion.clock());
            buf.writeFloat(motion.hurtAge());
            write(buf, motion.from());
            write(buf, motion.speed());
            write(buf, motion.ends());
            buf.writeFloat(motion.floors()[0]);
            buf.writeFloat(motion.floors()[1]);
            buf.writeFloat(motion.yaw());
            buf.writeFloat(motion.pitch());
            buf.writeBoolean(motion.narrow());
        }

        private static Moves read(RegistryFriendlyByteBuf buf) {
            UUID giant = UUIDUtil.STREAM_CODEC.decode(buf);
            Vec3 middle = buf.readVec3();
            float shock = buf.readFloat();
            GiantMove move = buf.readEnum(GiantMove.class);
            return new Moves(
                    giant,
                    middle,
                    shock,
                    new GiantMotion(
                            move,
                            buf.readByte() & 1,
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readFloat(),
                            read(buf, GiantStance.SIZE),
                            read(buf, GiantStance.SIZE),
                            read(buf, move.parts().size()),
                            new float[] {buf.readFloat(), buf.readFloat()},
                            buf.readFloat(),
                            buf.readFloat(),
                            buf.readBoolean()));
        }

        private static void write(RegistryFriendlyByteBuf buf, float[] values) {
            buf.writeVarInt(values.length);
            for (float value : values) {
                buf.writeFloat(value);
            }
        }

        private static float[] read(RegistryFriendlyByteBuf buf, int size) {
            if (buf.readVarInt() != size) {
                throw new DecoderException("A stance of another version");
            }
            float[] values = new float[size];
            for (int i = 0; i < size; i++) {
                values[i] = buf.readFloat();
            }
            return values;
        }

        @Override
        public Type<Moves> type() {
            return TYPE;
        }
    }

    /** How far her move is, so that every game keeps in step. */
    public record Beat(UUID giant, float age, float clock) implements CustomPacketPayload {
        public static final Type<Beat> TYPE = new Type<>(SlopBosses.id("giant_beat"));
        static final StreamCodec<RegistryFriendlyByteBuf, Beat> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            UUIDUtil.STREAM_CODEC.encode(buf, m.giant);
                            buf.writeFloat(m.age);
                            buf.writeFloat(m.clock);
                        },
                        buf ->
                                new Beat(
                                        UUIDUtil.STREAM_CODEC.decode(buf),
                                        buf.readFloat(),
                                        buf.readFloat()));

        @Override
        public Type<Beat> type() {
            return TYPE;
        }
    }

    /** She was hit. */
    public record Hit(UUID giant) implements CustomPacketPayload {
        public static final Type<Hit> TYPE = new Type<>(SlopBosses.id("giant_hit"));
        static final StreamCodec<RegistryFriendlyByteBuf, Hit> CODEC =
                StreamCodec.of(
                        (buf, m) -> UUIDUtil.STREAM_CODEC.encode(buf, m.giant),
                        buf -> new Hit(UUIDUtil.STREAM_CODEC.decode(buf)));

        @Override
        public Type<Hit> type() {
            return TYPE;
        }
    }

    /** She is no more. */
    public record Gone(UUID giant) implements CustomPacketPayload {
        public static final Type<Gone> TYPE = new Type<>(SlopBosses.id("giant_gone"));
        static final StreamCodec<RegistryFriendlyByteBuf, Gone> CODEC =
                StreamCodec.of(
                        (buf, m) -> UUIDUtil.STREAM_CODEC.encode(buf, m.giant),
                        buf -> new Gone(UUIDUtil.STREAM_CODEC.decode(buf)));

        @Override
        public Type<Gone> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Moves.TYPE, Moves.CODEC);
        PayloadTypeRegistry.playS2C().register(Beat.TYPE, Beat.CODEC);
        PayloadTypeRegistry.playS2C().register(Hit.TYPE, Hit.CODEC);
        PayloadTypeRegistry.playS2C().register(Gone.TYPE, Gone.CODEC);
    }

    /** For tests, whose players have no game that receives. */
    public static void listen(@Nullable BiConsumer<ServerPlayer, CustomPacketPayload> to) {
        listener = to;
    }

    static void send(ServerPlayer player, CustomPacketPayload message) {
        BiConsumer<ServerPlayer, CustomPacketPayload> heard = listener;
        if (heard != null) {
            heard.accept(player, message);
        }
        if (ServerPlayNetworking.canSend(player, message.type())) {
            ServerPlayNetworking.send(player, message);
        }
    }
}
