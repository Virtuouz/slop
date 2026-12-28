package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.impl.Messages;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public final class SlopGravesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Standing.TYPE,
                (message, context) ->
                        SeenGraves.standing(message, context.player().level().getGameTime()));
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Ended.TYPE, (message, context) -> SeenGraves.ended(message));
        ClientTickEvents.END_CLIENT_TICK.register(SeenGraves::tick);
        ClientTickEvents.END_CLIENT_TICK.register(Opening::tick);
        DeathsMenu.register();
        WorldRenderEvents.AFTER_ENTITIES.register(FlameRenderer::draw);
        ClientEntityEvents.ENTITY_UNLOAD.register(
                (entity, level) -> SeenGraves.gone(entity.getId()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SeenGraves.clear());
    }
}
