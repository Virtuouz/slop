package io.github.virtuouz.slop.biomes.atmosphere;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.data.Atmosphere;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A world's biomes stay the same until restart, so once at login is enough. */
public record AtmosphereMessage(Map<ResourceLocation, Atmosphere> biomes)
        implements CustomPacketPayload {
    public static final Type<AtmosphereMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopBiomes.MOD_ID, "atmosphere"));

    public static final StreamCodec<ByteBuf, AtmosphereMessage> CODEC =
            ByteBufCodecs.fromCodec(Codec.unboundedMap(ResourceLocation.CODEC, Atmosphere.CODEC))
                    .map(AtmosphereMessage::new, AtmosphereMessage::biomes);

    public static void register() {
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (ServerPlayNetworking.canSend(handler, TYPE)) {
                AtmosphereMessage message = of(server.registryAccess());
                if (!message.biomes.isEmpty()) {
                    sender.sendPacket(message);
                }
            }
        });
    }

    public static AtmosphereMessage of(RegistryAccess access) {
        return new AtmosphereMessage(
                SlopBiomes.all(access).stream()
                        .filter(own -> !own.atmosphere().equals(Atmosphere.NONE))
                        .collect(Collectors.toUnmodifiableMap(OwnBiome::id, OwnBiome::atmosphere)));
    }

    @Override
    public Type<AtmosphereMessage> type() {
        return TYPE;
    }
}
