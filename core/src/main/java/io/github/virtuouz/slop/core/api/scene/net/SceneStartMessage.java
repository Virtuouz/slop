package io.github.virtuouz.slop.core.api.scene.net;

import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A scene, whole, and where its clock is. The player's game works out the rest. */
public record SceneStartMessage(
        UUID run,
        ResourceLocation scene,
        CompoundTag definition,
        Vec3 origin,
        int clock,
        int next,
        boolean running)
        implements CustomPacketPayload {
    public static final Type<SceneStartMessage> TYPE = new Type<>(Scenes.id("scene_start"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SceneStartMessage> CODEC =
            StreamCodec.of(
                    (buf, m) -> {
                        UUIDUtil.STREAM_CODEC.encode(buf, m.run);
                        ResourceLocation.STREAM_CODEC.encode(buf, m.scene);
                        ByteBufCodecs.TRUSTED_COMPOUND_TAG.encode(buf, m.definition);
                        buf.writeVec3(m.origin);
                        buf.writeVarInt(m.clock);
                        buf.writeVarInt(m.next);
                        buf.writeBoolean(m.running);
                    },
                    buf ->
                            new SceneStartMessage(
                                    UUIDUtil.STREAM_CODEC.decode(buf),
                                    ResourceLocation.STREAM_CODEC.decode(buf),
                                    ByteBufCodecs.TRUSTED_COMPOUND_TAG.decode(buf),
                                    buf.readVec3(),
                                    buf.readVarInt(),
                                    buf.readVarInt(),
                                    buf.readBoolean()));

    @Override
    public Type<SceneStartMessage> type() {
        return TYPE;
    }
}
