package io.github.virtuouz.slop.mobaffixes.client;

import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.mobaffixes.body.BodyPose;
import io.github.virtuouz.slop.mobaffixes.client.model.BossModels;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.EntityType;

/** Shows tiered mobs and titled minibosses with their own models, if the player has GeckoLib. */
public final class SlopMobAffixesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSettings.load();
        SpawnEggLooks.register();
        // The Diamond skeleton's bone shard is a snowball to the game.
        EntityRendererRegistry.register(EntityType.SNOWBALL, BoneShardRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(
                BossPoses.Pose.TYPE,
                (pose, context) -> VisibleBosses.put(pose, context.player().level().getGameTime()));
        EnemyHitboxes.register(
                entity -> entity.level().isClientSide() && VisibleBosses.isPart(entity));
        ClientPlayNetworking.registerGlobalReceiver(
                BodyPose.TYPE, (body, context) -> VisibleBosses.put(body));
        ClientPlayNetworking.registerGlobalReceiver(
                MobLooks.Look.TYPE,
                (look, context) -> VisibleBosses.put(look, context.client().level));
        // What the server says about a mob can arrive before the mob itself does.
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> VisibleBosses.apply(entity));
        ClientEntityEvents.ENTITY_UNLOAD.register(
                (entity, level) -> VisibleBosses.remove(entity.getId()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> VisibleBosses.clear());
        // Nothing outside the model package may mention GeckoLib's classes.
        if (FabricLoader.getInstance().isModLoaded("geckolib")) {
            BossModels.register();
        }
    }
}
