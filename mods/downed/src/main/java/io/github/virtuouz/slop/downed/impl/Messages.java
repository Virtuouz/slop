package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.downed.SlopDowned;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What players' games are told, if they have the mod, and what they say. */
public final class Messages {
    static final Perf.Part PERF = Perf.part(SlopDowned.MOD_ID, "players who are down");

    /**
     * Somebody is down, or is no longer.
     *
     * @param left seconds, below 0 if they are not down any more
     */
    public record State(
            UUID player, float left, float whole, float done, float takes, List<String> helpers)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(SlopDowned.id("state"));
        static final StreamCodec<ByteBuf, State> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        State::player,
                        ByteBufCodecs.FLOAT,
                        State::left,
                        ByteBufCodecs.FLOAT,
                        State::whole,
                        ByteBufCodecs.FLOAT,
                        State::done,
                        ByteBufCodecs.FLOAT,
                        State::takes,
                        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
                        State::helpers,
                        State::new);

        static State up(UUID player) {
            return new State(player, -1, 0, 0, 0, List.of());
        }

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    /** The player wants to die now. */
    public record GiveUp() implements CustomPacketPayload {
        public static final Type<GiveUp> TYPE = new Type<>(SlopDowned.id("give_up"));
        static final StreamCodec<ByteBuf, GiveUp> CODEC = StreamCodec.unit(new GiveUp());

        @Override
        public Type<GiveUp> type() {
            return TYPE;
        }
    }

    /**
     * What the player's game needs of the server's settings.
     *
     * @param items those of which one gets the player up by their own hand, so that their game asks
     * @param giveUpSeconds how long the key has to be held
     */
    public record Shared(List<ResourceLocation> items, double giveUpSeconds)
            implements CustomPacketPayload {
        public static final Type<Shared> TYPE = new Type<>(SlopDowned.id("settings"));
        static final StreamCodec<ByteBuf, Shared> CODEC =
                StreamCodec.composite(
                        ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()),
                        Shared::items,
                        ByteBufCodecs.DOUBLE,
                        Shared::giveUpSeconds,
                        Shared::new);

        private static Shared own() {
            return new Shared(
                    Ways.loaded().values().stream()
                            .filter(way -> way.how() == WayFiles.How.USE)
                            .flatMap(way -> way.item().items().stream())
                            .flatMap(items -> items.stream())
                            .map(item -> BuiltInRegistries.ITEM.getKey(item.value()))
                            .distinct()
                            .sorted()
                            .toList(),
                    SlopDowned.CONFIG.get().giveUpSeconds());
        }

        @Override
        public Type<Shared> type() {
            return TYPE;
        }
    }

    private static SyncedSettings<Shared> shared;

    private Messages() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.playC2S().register(GiveUp.TYPE, GiveUp.CODEC);
        shared = SyncedSettings.register(Shared.TYPE, Shared.CODEC, Shared::own, PERF);
        ServerPlayNetworking.registerGlobalReceiver(
                GiveUp.TYPE, (message, context) -> Downs.giveUp(context.player()));
    }

    /** For the player's game, which receives them. */
    public static SyncedSettings<Shared> shared() {
        return shared;
    }

    static boolean knows(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, State.TYPE);
    }

    static void send(ServerPlayer to, State state) {
        if (knows(to)) {
            ServerPlayNetworking.send(to, state);
        }
    }

    /** To the player and everyone who sees them. */
    static void show(ServerPlayer player, State state) {
        send(player, state);
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player) {
                send(other, state);
            }
        }
    }
}
