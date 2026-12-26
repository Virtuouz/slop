package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a player does that the server can't see, as it isn't told their keys. Only a wish: whether
 * anything comes of it is up to the server.
 */
public record KeyMessage(Key key) implements CustomPacketPayload {
    /** The order is part of the message, so new ones go to the end. */
    public enum Key {
        /** Jump, while gliding. */
        BEAT,
        /** Began to walk against a wall while sneaking. */
        PRESS,
        /** No longer does that. */
        LET_GO,
        /** Held use with an empty hand while sneaking. */
        CALL
    }

    public static final CustomPacketPayload.Type<KeyMessage> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("trim_key"));

    static final StreamCodec<RegistryFriendlyByteBuf, KeyMessage> CODEC =
            ByteBufCodecs.VAR_INT
                    .map(
                            // Anything odd is letting go, which does nothing.
                            i ->
                                    new KeyMessage(
                                            i >= 0 && i < Key.values().length
                                                    ? Key.values()[i]
                                                    : Key.LET_GO),
                            message -> message.key.ordinal())
                    .cast();

    static void register() {
        PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
        PayloadTypeRegistry.playS2C().register(BeatMessage.TYPE, BeatMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                TYPE, (message, context) -> pressed(context.player(), message.key));
    }

    private static void pressed(ServerPlayer player, Key key) {
        switch (key) {
            case BEAT -> WingBeat.ask(player);
            case PRESS -> WallPass.press(player, true);
            case LET_GO -> WallPass.press(player, false);
            case CALL -> CallHorse.call(player);
        }
    }

    @Override
    public CustomPacketPayload.Type<KeyMessage> type() {
        return TYPE;
    }
}
