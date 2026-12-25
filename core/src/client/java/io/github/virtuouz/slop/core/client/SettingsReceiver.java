package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player's side of {@link SyncedSettings}. */
public final class SettingsReceiver {
    private SettingsReceiver() {}

    public static <T extends CustomPacketPayload> void register(SyncedSettings<T> settings) {
        ClientPlayNetworking.registerGlobalReceiver(
                settings.type(), (received, context) -> settings.receive(received));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> settings.receive(null));
    }
}
