package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Turns away players without the engine while they join. The payload is never sent: a game with the
 * engine tells the server that it can receive it, and Fabric lets the server ask.
 */
public final class JoinCheck implements CustomPacketPayload {
    /** Raise the number when the engine's messages change, so older games are turned away too. */
    public static final CustomPacketPayload.Type<JoinCheck> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "engine_16"));

    private static final JoinCheck INSTANCE = new JoinCheck();

    private JoinCheck() {}

    public static void register() {
        PayloadTypeRegistry.configurationS2C()
                .register(TYPE, StreamCodec.<FriendlyByteBuf, JoinCheck>unit(INSTANCE));
        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (!ServerConfigurationNetworking.canSend(handler, TYPE)) {
                // The fallback is what a game without the mod shows.
                handler.disconnect(
                        Component.translatableWithFallback(
                                "disconnect.slop_combat.missing",
                                "This server needs Slop Combat. Install Slop Combat and"
                                        + " Fabric API, in the server's version, then join"
                                        + " again."));
            }
        });
    }

    @Override
    public CustomPacketPayload.Type<JoinCheck> type() {
        return TYPE;
    }
}
