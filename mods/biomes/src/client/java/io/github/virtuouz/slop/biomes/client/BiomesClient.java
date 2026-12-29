package io.github.virtuouz.slop.biomes.client;

import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.atmosphere.AtmosphereMessage;
import io.github.virtuouz.slop.biomes.atmosphere.AtmosphereSettings;
import io.github.virtuouz.slop.biomes.atmosphere.Blend;
import io.github.virtuouz.slop.biomes.data.Atmosphere;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;

public final class BiomesClient implements ClientModInitializer {
    public static final Blend BLEND = new Blend();
    private static Map<ResourceLocation, Atmosphere> biomes = Map.of();
    private static ClientLevel level;
    private static long lastTick;
    private static BooleanSupplier shaders;

    @Override
    public void onInitializeClient() {
        AtmosphereSettings.setEnabled(
                AtmosphereSettings.load(
                        FabricLoader.getInstance()
                                .getConfigDir()
                                .resolve("slop_biomes_client.json")));
        shaders = iris();
        ClientPlayNetworking.registerGlobalReceiver(
                AtmosphereMessage.TYPE, (message, context) -> biomes = message.biomes());
        ClientPlayNetworking.registerGlobalReceiver(
                AtmosphereMessage.LEGACY, (message, context) -> biomes = message.biomes());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            biomes = Map.of();
            level = null;
            BLEND.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(BiomesClient::tick);
    }

    private static void tick(Minecraft game) {
        if (level != game.level) {
            level = game.level;
            BLEND.clear();
        }
        if (level == null || biomes.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        double elapsed = (now - lastTick) * 1.0E-9;
        lastTick = now;
        if (!AtmosphereSettings.enabled() || shaders.getAsBoolean()) {
            BLEND.clear();
            return;
        }
        Camera camera = game.gameRenderer.getMainCamera();
        if (game.isPaused()
                || !camera.isInitialized()
                || !level.isLoaded(camera.getBlockPosition())) {
            return;
        }
        Atmosphere target =
                level.getBiome(camera.getBlockPosition())
                        .unwrapKey()
                        .map(key -> biomes.get(key.location()))
                        .orElse(Atmosphere.NONE);
        BLEND.tick(
                target, camera.getPosition().y, game.options.hideLightningFlash().get(), elapsed);
    }

    /** If Iris is there but can't tell us, leave the picture to it. */
    private static BooleanSupplier iris() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return () -> false;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            Method inUse = api.getMethod("isShaderPackInUse");
            return () -> {
                try {
                    return (boolean) inUse.invoke(instance);
                } catch (ReflectiveOperationException | LinkageError e) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException | LinkageError e) {
            SlopBiomes.LOGGER.warn("Can't ask Iris for its shader pack", e);
            return () -> true;
        }
    }
}
