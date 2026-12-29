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
public record AtmosphereMessage(
        Type<AtmosphereMessage> type, Map<ResourceLocation, Atmosphere> biomes)
        implements CustomPacketPayload {
    // Older clients reject negative fog when decoding the entire map.
    public static final Type<AtmosphereMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopBiomes.MOD_ID, "atmosphere_v2"));
    public static final Type<AtmosphereMessage> LEGACY =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopBiomes.MOD_ID, "atmosphere"));

    public static final StreamCodec<ByteBuf, AtmosphereMessage> CODEC = codec(TYPE);

    private static StreamCodec<ByteBuf, AtmosphereMessage> codec(Type<AtmosphereMessage> type) {
        return ByteBufCodecs.fromCodec(Codec.unboundedMap(ResourceLocation.CODEC, Atmosphere.CODEC))
                .map(map -> new AtmosphereMessage(type, map), AtmosphereMessage::biomes);
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
        PayloadTypeRegistry.playS2C().register(LEGACY, codec(LEGACY));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            boolean current = ServerPlayNetworking.canSend(handler, TYPE);
            if (current || ServerPlayNetworking.canSend(handler, LEGACY)) {
                AtmosphereMessage message = of(server.registryAccess(), current ? TYPE : LEGACY);
                if (!message.biomes.isEmpty()) {
                    sender.sendPacket(message);
                }
            }
        });
    }

    public static AtmosphereMessage of(RegistryAccess access, Type<AtmosphereMessage> type) {
        return new AtmosphereMessage(
                type,
                SlopBiomes.all(access).stream()
                        .filter(own -> type != LEGACY || own.atmosphere().fog() >= 0)
                        .filter(own -> !own.atmosphere().equals(Atmosphere.NONE))
                        .collect(Collectors.toUnmodifiableMap(OwnBiome::id, OwnBiome::atmosphere)));
    }
}
