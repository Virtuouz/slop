package io.github.virtuouz.slop.packs.impl;

import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.packs.SlopPacks;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** What the server and the players' games tell each other. */
public final class Messages {
    private static final Perf.Part PERF = Perf.part(SlopPacks.MOD_ID, "packs");

    /** The player presses the key for the pack on their back. */
    public record Open() implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(SlopPacks.id("open"));
        static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** How the player wants their pack to look. */
    public record Choose(PackLook look) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(SlopPacks.id("look"));
        static final StreamCodec<ByteBuf, Choose> CODEC =
                PackLook.STREAM_CODEC.map(Choose::new, Choose::look);

        @Override
        public Type<Choose> type() {
            return TYPE;
        }
    }

    /**
     * What somebody wears, as far as others see it.
     *
     * @param kind empty if they wear nothing, and for others also if it is hidden
     */
    public record Worn(UUID player, Optional<PackKind> kind, PackLook look)
            implements CustomPacketPayload {
        public static final Type<Worn> TYPE = new Type<>(SlopPacks.id("worn"));
        static final StreamCodec<ByteBuf, Worn> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Worn::player,
                        ByteBufCodecs.optional(PackKind.STREAM_CODEC),
                        Worn::kind,
                        PackLook.STREAM_CODEC,
                        Worn::look,
                        Worn::new);

        static Worn of(ServerPlayer player, boolean forOthers) {
            PackLook look = WornPacks.look(player);
            return new Worn(
                    player.getUUID(),
                    forOthers && look == PackLook.HIDDEN
                            ? Optional.empty()
                            : WornPacks.kind(player),
                    look);
        }

        @Override
        public Type<Worn> type() {
            return TYPE;
        }
    }

    /**
     * What the player's game needs of the server's settings.
     *
     * @param rows of each pack
     */
    public record Shared(List<Integer> rows, int smallPercent) implements CustomPacketPayload {
        public static final Type<Shared> TYPE = new Type<>(SlopPacks.id("settings"));
        static final StreamCodec<ByteBuf, Shared> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(PackKind.ALL.size())),
                        Shared::rows,
                        ByteBufCodecs.VAR_INT,
                        Shared::smallPercent,
                        Shared::new);

        private static Shared own() {
            PacksConfig config = SlopPacks.CONFIG.get();
            return new Shared(config.rows().all(), config.smallPercent());
        }

        @Override
        public Type<Shared> type() {
            return TYPE;
        }
    }

    private static SyncedSettings<Shared> shared;

    private Messages() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Open.TYPE, Open.CODEC);
        PayloadTypeRegistry.playC2S().register(Choose.TYPE, Choose.CODEC);
        PayloadTypeRegistry.playS2C().register(Worn.TYPE, Worn.CODEC);
        shared = SyncedSettings.register(Shared.TYPE, Shared.CODEC, Shared::own, PERF);
        ServerPlayNetworking.registerGlobalReceiver(
                Open.TYPE, (message, context) -> PackMenu.openWorn(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(
                Choose.TYPE,
                (message, context) -> WornPacks.choose(context.player(), message.look()));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> send(handler.player, Worn.of(handler.player, false)));
        // Also if they wear nothing: they may have when they were seen the last time.
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayer player) {
                send(viewer, Worn.of(player, true));
            }
        });
    }

    /** For the player's game, which receives them. */
    public static SyncedSettings<Shared> shared() {
        return shared;
    }

    private static void send(ServerPlayer to, CustomPacketPayload message) {
        if (ServerPlayNetworking.canSend(to, message.type())) {
            ServerPlayNetworking.send(to, message);
        }
    }

    /** Tells the wearer and everyone who sees them. */
    static void show(ServerPlayer player) {
        if (player.connection == null) {
            return;
        }
        send(player, Worn.of(player, false));
        Worn worn = Worn.of(player, true);
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player) {
                send(other, worn);
            }
        }
    }
}
