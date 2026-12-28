package io.github.virtuouz.slop.events.client;

import io.github.virtuouz.slop.events.Figure;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Shows the figures of encounters as they are meant. Without it they are husks in disguise. */
public final class SlopEventsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(
                Figure.Look.TYPE, (look, context) -> Figures.put(look));
        ClientTickEvents.END_WORLD_TICK.register(level -> Figures.tick());
        ClientEntityEvents.ENTITY_UNLOAD.register(
                (entity, level) -> Figures.remove(entity.getId()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Figures.clear());
    }
}
