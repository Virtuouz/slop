package io.github.virtuouz.slop.mobaffixes.client;

import io.github.virtuouz.slop.mobaffixes.client.model.BossModels;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

/** Shows the titled minibosses with their own models, if the player also has GeckoLib. */
public final class SlopMobAffixesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(
                BossPoses.Pose.TYPE, (pose, context) -> VisibleBosses.put(pose));
        ClientEntityEvents.ENTITY_UNLOAD.register(
                (entity, level) -> VisibleBosses.remove(entity.getId()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> VisibleBosses.clear());
        // Nothing outside the model package may mention GeckoLib's classes.
        if (FabricLoader.getInstance().isModLoaded("geckolib")) {
            BossModels.register();
        }
    }
}
