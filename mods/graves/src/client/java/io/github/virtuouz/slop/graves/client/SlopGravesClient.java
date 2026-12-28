package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.client.sorrow.SorrowRenderer;
import io.github.virtuouz.slop.graves.impl.Messages;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.InteractionResult;

public final class SlopGravesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Standing.TYPE,
                (message, context) ->
                        SeenGraves.standing(message, context.player().level().getGameTime()));
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Ended.TYPE, (message, context) -> SeenGraves.ended(message));
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Merchant.TYPE, (message, context) -> SeenSorrows.told(message));
        ClientTickEvents.END_CLIENT_TICK.register(SeenGraves::tick);
        ClientTickEvents.END_CLIENT_TICK.register(Opening::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(FlameRenderer::draw);
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            SeenGraves.gone(entity.getId());
            SeenSorrows.gone(entity.getId());
        });
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> SeenSorrows.loaded(entity));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            SeenGraves.clear();
            SeenSorrows.clear();
        });
        // Else this game would believe that it feeds or mounts a horse. The game clicks twice: first
        // at a point of the entity, which means nothing here, and then, without one, at all of it.
        UseEntityCallback.EVENT.register(
                (player, level, hand, entity, hit) ->
                        level.isClientSide
                                        && hit == null
                                        && !player.isSpectator()
                                        && SeenSorrows.is(entity)
                                ? InteractionResult.SUCCESS
                                : InteractionResult.PASS);
        // Nothing outside its package may mention GeckoLib's classes.
        if (FabricLoader.getInstance().isModLoaded("geckolib")) {
            SorrowRenderer.register();
        }
    }
}
