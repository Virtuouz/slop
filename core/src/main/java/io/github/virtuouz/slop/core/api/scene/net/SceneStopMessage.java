package io.github.virtuouz.slop.core.api.scene.net;

import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A scene is over for this player.
 *
 * @param completed it ran to its end, rather than being cut off or left behind
 */
public record SceneStopMessage(UUID run, boolean completed) implements CustomPacketPayload {
    public static final Type<SceneStopMessage> TYPE = new Type<>(Scenes.id("scene_stop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SceneStopMessage> CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC,
                    SceneStopMessage::run,
                    ByteBufCodecs.BOOL,
                    SceneStopMessage::completed,
                    SceneStopMessage::new);

    @Override
    public Type<SceneStopMessage> type() {
        return TYPE;
    }
}
