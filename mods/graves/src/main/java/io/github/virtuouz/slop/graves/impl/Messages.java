package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What the games of players with the mod are told, to draw graves. */
public final class Messages {
    /** How far away the end of a grave is still seen, in blocks. */
    private static final double SEEN = 64;

    /**
     * A grave the player sees. Their game counts on from there by itself.
     *
     * @param entity that stands for it in the world
     * @param left ticks
     * @param whole ticks it had at first
     * @param running whether its time runs just now
     * @param opens whether this player can open it
     */
    public record Standing(
            int entity, UUID grave, int left, int whole, boolean running, boolean opens)
            implements CustomPacketPayload {
        public static final Type<Standing> TYPE = new Type<>(SlopGraves.id("standing"));
        static final StreamCodec<ByteBuf, Standing> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Standing::entity,
                        UUIDUtil.STREAM_CODEC,
                        Standing::grave,
                        ByteBufCodecs.VAR_INT,
                        Standing::left,
                        ByteBufCodecs.VAR_INT,
                        Standing::whole,
                        ByteBufCodecs.BOOL,
                        Standing::running,
                        ByteBufCodecs.BOOL,
                        Standing::opens,
                        Standing::new);

        @Override
        public Type<Standing> type() {
            return TYPE;
        }
    }

    /**
     * A grave popped or was saved, and is gone from the world. Not sent for one that was emptied.
     *
     * @param saved else it popped
     */
    public record Ended(UUID grave, double x, double y, double z, boolean saved)
            implements CustomPacketPayload {
        public static final Type<Ended> TYPE = new Type<>(SlopGraves.id("ended"));
        static final StreamCodec<ByteBuf, Ended> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Ended::grave,
                        ByteBufCodecs.DOUBLE,
                        Ended::x,
                        ByteBufCodecs.DOUBLE,
                        Ended::y,
                        ByteBufCodecs.DOUBLE,
                        Ended::z,
                        ByteBufCodecs.BOOL,
                        Ended::saved,
                        Ended::new);

        @Override
        public Type<Ended> type() {
            return TYPE;
        }
    }

    /**
     * This horse is Sorrow. Sent before the horse itself, and whenever it does something else.
     *
     * @param since how many ticks ago the clip began
     */
    public record Merchant(int entity, Clip clip, int since) implements CustomPacketPayload {
        public static final Type<Merchant> TYPE = new Type<>(SlopGraves.id("merchant"));
        static final StreamCodec<ByteBuf, Merchant> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Merchant::entity,
                        ByteBufCodecs.idMapper(at -> Clip.values()[at], Clip::ordinal),
                        Merchant::clip,
                        ByteBufCodecs.VAR_INT,
                        Merchant::since,
                        Merchant::new);

        @Override
        public Type<Merchant> type() {
            return TYPE;
        }
    }

    private Messages() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(Standing.TYPE, Standing.CODEC);
        PayloadTypeRegistry.playS2C().register(Ended.TYPE, Ended.CODEC);
        PayloadTypeRegistry.playS2C().register(Merchant.TYPE, Merchant.CODEC);
    }

    /** Whether their game draws graves itself. */
    static boolean draws(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Standing.TYPE);
    }

    static void send(ServerPlayer to, CustomPacketPayload message) {
        if (ServerPlayNetworking.canSend(to, message.type())) {
            ServerPlayNetworking.send(to, message);
        }
    }

    static void ended(ServerLevel level, GraveRecord grave, Vec3 pos, boolean saved) {
        Ended message = new Ended(grave.id(), pos.x, pos.y, pos.z, saved);
        PlayerLookup.around(level, pos, SEEN).forEach(player -> send(player, message));
    }
}
