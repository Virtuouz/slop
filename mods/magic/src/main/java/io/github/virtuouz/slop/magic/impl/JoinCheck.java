package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.magic.SlopMagic;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Turns away players without the mod while they join. The payload is never sent: a game with the
 * mod tells the server that it can receive it, and Fabric lets the server ask.
 */
public final class JoinCheck implements CustomPacketPayload {
    /** Raise the number when the messages change, so older games are turned away too. */
    public static final CustomPacketPayload.Type<JoinCheck> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopMagic.MOD_ID, "protocol_1"));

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
                                "disconnect.slop_magic.missing",
                                "This server needs Slop Magic. Install Slop Magic, Slop"
                                        + " Weapons and Fabric API, in the server's versions,"
                                        + " then join again."));
            }
        });
    }

    @Override
    public CustomPacketPayload.Type<JoinCheck> type() {
        return TYPE;
    }
}
