package io.github.virtuouz.slop.core.api.scene.net;

import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Where the clock of a scene is now: once a second, and when it stops or passes a step. */
public record SceneClockMessage(UUID run, int clock, int next, boolean running)
        implements CustomPacketPayload {
    public static final Type<SceneClockMessage> TYPE = new Type<>(Scenes.id("scene_clock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SceneClockMessage> CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC,
                    SceneClockMessage::run,
                    ByteBufCodecs.VAR_INT,
                    SceneClockMessage::clock,
                    ByteBufCodecs.VAR_INT,
                    SceneClockMessage::next,
                    ByteBufCodecs.BOOL,
                    SceneClockMessage::running,
                    SceneClockMessage::new);

    @Override
    public Type<SceneClockMessage> type() {
        return TYPE;
    }
}
