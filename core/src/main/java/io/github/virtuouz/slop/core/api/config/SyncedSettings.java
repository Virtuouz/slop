package io.github.virtuouz.slop.core.api.config;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Settings of the server that a player's game needs, such as for tooltips. Sent when they join and
 * when {@code /slop reload} changed them. For a mod that players have too; its client code passes
 * this to {@code SettingsReceiver} in the core's client part.
 */
public final class SyncedSettings<T extends CustomPacketPayload> {
    private static final int TICKS = 40;

    private final CustomPacketPayload.Type<T> type;
    private final Supplier<T> own;
    private T sent;
    // Set by the player's game to what the server sent.
    private volatile T received;

    private SyncedSettings(CustomPacketPayload.Type<T> type, Supplier<T> own) {
        this.type = type;
        this.own = own;
    }

    /**
     * Call once, while the mod starts.
     *
     * @param own what this game has itself
     * @param part what the work counts as in {@code /slop perf}
     */
    public static <T extends CustomPacketPayload> SyncedSettings<T> register(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Supplier<T> own,
            Perf.Part part) {
        SyncedSettings<T> settings = new SyncedSettings<>(type, own);
        PayloadTypeRegistry.playS2C().register(type, codec);
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> settings.send(handler.player, own.get()));
        // There is no event for /slop reload.
        ServerTickEvents.END_SERVER_TICK.register(
                part.server(server -> {
                    if (server.getTickCount() % TICKS != 0) {
                        return;
                    }
                    T now = own.get();
                    if (!now.equals(settings.sent)) {
                        settings.sent = now;
                        server.getPlayerList()
                                .getPlayers()
                                .forEach(player -> settings.send(player, now));
                    }
                }));
        return settings;
    }

    private void send(ServerPlayer player, T settings) {
        if (ServerPlayNetworking.canSend(player, type)) {
            ServerPlayNetworking.send(player, settings);
        }
    }

    public CustomPacketPayload.Type<T> type() {
        return type;
    }

    /** For the player's game: what the server sent, or null when it is left. */
    public void receive(T settings) {
        received = settings;
    }

    /** The server's settings, or this game's own while it has none. */
    public T shown() {
        T settings = received;
        return settings == null ? own.get() : settings;
    }
}
