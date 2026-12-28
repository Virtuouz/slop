package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.graves.SlopGraves;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where players last stood on solid ground, for graves of those who fall out of the world. */
record Ground(ResourceKey<Level> level, Vec3 pos) {
    private static final Codec<Ground> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceKey.codec(Registries.DIMENSION)
                                            .fieldOf("level")
                                            .forGetter(Ground::level),
                                    Vec3.CODEC.fieldOf("pos").forGetter(Ground::pos))
                            .apply(i, Ground::new));
    private static final AttachmentType<Ground> LAST =
            AttachmentRegistry.createPersistent(SlopGraves.id("ground"), CODEC);

    static void register() {}

    static void look(ServerPlayer player) {
        if (!player.isAlive()
                || player.isSpectator()
                || !player.getRootVehicle().onGround()
                || !Places.isGround(player.serverLevel(), player.position())) {
            return;
        }
        player.setAttached(LAST, new Ground(player.level().dimension(), player.position()));
    }

    /** In this dimension, if they stood somewhere since they came. */
    @Nullable
    static Vec3 last(ServerPlayer player, ServerLevel level) {
        Ground last = player.getAttached(LAST);
        return last != null && last.level == level.dimension() ? last.pos : null;
    }
}
