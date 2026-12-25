package io.github.virtuouz.slop.bosses.beam;

import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What players' games are told of beams. */
public final class BeamMessages {
    private static final int MOST_POINTS = 4096;

    @Nullable private static volatile BiConsumer<ServerPlayer, CustomPacketPayload> listener;

    private BeamMessages() {}

    /**
     * A beam, whole: its data, where it starts or out of which part of the sky, what is known of
     * its way and how old it is.
     */
    public record Start(
            UUID run,
            CompoundTag definition,
            Vec3 start,
            Optional<Vec3> sky,
            List<Vec3> aims,
            boolean following,
            int age)
            implements CustomPacketPayload {
        public static final Type<Start> TYPE = new Type<>(SlopBosses.id("beam_start"));
        static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            UUIDUtil.STREAM_CODEC.encode(buf, m.run);
                            ByteBufCodecs.TRUSTED_COMPOUND_TAG.encode(buf, m.definition);
                            buf.writeVec3(m.start);
                            buf.writeOptional(m.sky, (to, sky) -> to.writeVec3(sky));
                            points(buf, m.aims);
                            buf.writeBoolean(m.following);
                            buf.writeVarInt(m.age);
                        },
                        buf ->
                                new Start(
                                        UUIDUtil.STREAM_CODEC.decode(buf),
                                        ByteBufCodecs.TRUSTED_COMPOUND_TAG.decode(buf),
                                        buf.readVec3(),
                                        buf.readOptional(from -> from.readVec3()),
                                        points(buf),
                                        buf.readBoolean(),
                                        buf.readVarInt()));

        @Override
        public Type<Start> type() {
            return TYPE;
        }
    }

    /** How old it is, where it starts now, and more of its way, from this tick of the column. */
    public record Move(UUID run, int age, Vec3 start, int from, List<Vec3> aims)
            implements CustomPacketPayload {
        public static final Type<Move> TYPE = new Type<>(SlopBosses.id("beam_move"));
        static final StreamCodec<RegistryFriendlyByteBuf, Move> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            UUIDUtil.STREAM_CODEC.encode(buf, m.run);
                            buf.writeVarInt(m.age);
                            buf.writeVec3(m.start);
                            buf.writeVarInt(m.from);
                            points(buf, m.aims);
                        },
                        buf ->
                                new Move(
                                        UUIDUtil.STREAM_CODEC.decode(buf),
                                        buf.readVarInt(),
                                        buf.readVec3(),
                                        buf.readVarInt(),
                                        points(buf)));

        @Override
        public Type<Move> type() {
            return TYPE;
        }
    }

    /** It is over, fire and all. */
    public record Stop(UUID run) implements CustomPacketPayload {
        public static final Type<Stop> TYPE = new Type<>(SlopBosses.id("beam_stop"));
        static final StreamCodec<RegistryFriendlyByteBuf, Stop> CODEC =
                StreamCodec.of(
                        (buf, m) -> UUIDUtil.STREAM_CODEC.encode(buf, m.run),
                        buf -> new Stop(UUIDUtil.STREAM_CODEC.decode(buf)));

        @Override
        public Type<Stop> type() {
            return TYPE;
        }
    }

    private static void points(RegistryFriendlyByteBuf buf, List<Vec3> points) {
        buf.writeCollection(points, (to, point) -> to.writeVec3(point));
    }

    private static List<Vec3> points(RegistryFriendlyByteBuf buf) {
        return buf.readList(from -> from.readVec3()).stream().limit(MOST_POINTS).toList();
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Start.TYPE, Start.CODEC);
        PayloadTypeRegistry.playS2C().register(Move.TYPE, Move.CODEC);
        PayloadTypeRegistry.playS2C().register(Stop.TYPE, Stop.CODEC);
    }

    /** For tests, whose players have no game that receives. */
    public static void listen(BiConsumer<ServerPlayer, CustomPacketPayload> to) {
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
