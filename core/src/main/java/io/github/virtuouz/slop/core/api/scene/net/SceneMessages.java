package io.github.virtuouz.slop.core.api.scene.net;

import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** What players' games are told of scenes. */
public final class SceneMessages {
    @Nullable private static volatile BiConsumer<ServerPlayer, CustomPacketPayload> listener;

    private SceneMessages() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(SceneStartMessage.TYPE, SceneStartMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(SceneClockMessage.TYPE, SceneClockMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(SceneStopMessage.TYPE, SceneStopMessage.CODEC);
    }

    /** For tests, whose players have no game that receives. */
    public static void listen(BiConsumer<ServerPlayer, CustomPacketPayload> to) {
        listener = to;
    }

    public static void send(ServerPlayer player, CustomPacketPayload message) {
        BiConsumer<ServerPlayer, CustomPacketPayload> heard = listener;
        if (heard != null) {
            heard.accept(player, message);
        }
        if (ServerPlayNetworking.canSend(player, message.type())) {
            ServerPlayNetworking.send(player, message);
        }
    }
}
