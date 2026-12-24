package io.github.virtuouz.slop.bosses.net;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Shakes a player's view. The strength, from 0 to 1, is already less the farther the player is. */
public record ShakeMessage(float strength, int ticks) implements CustomPacketPayload {
    public static final Type<ShakeMessage> TYPE = new Type<>(SlopBosses.id("shake"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShakeMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT,
                    ShakeMessage::strength,
                    ByteBufCodecs.VAR_INT,
                    ShakeMessage::ticks,
                    ShakeMessage::new);

    public static void register() {
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
    }

    /** Shakes the view of everyone within the radius, most where it happens. */
    public static void send(ServerLevel level, Vec3 at, double radius, float strength, int ticks) {
        for (ServerPlayer player : PlayerLookup.around(level, at, radius)) {
            float near = (float) (1 - player.position().distanceTo(at) / radius);
            if (near > 0 && ServerPlayNetworking.canSend(player, TYPE)) {
                ServerPlayNetworking.send(player, new ShakeMessage(strength * near, ticks));
            }
        }
    }

    @Override
    public Type<ShakeMessage> type() {
        return TYPE;
    }
}
