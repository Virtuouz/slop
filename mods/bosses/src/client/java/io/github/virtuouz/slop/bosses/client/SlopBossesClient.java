package io.github.virtuouz.slop.bosses.client;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffects;
import io.github.virtuouz.slop.bosses.bolt.Bolts;
import io.github.virtuouz.slop.bosses.called.CalledMobs;
import io.github.virtuouz.slop.bosses.client.attack.AttackEffectRenderer;
import io.github.virtuouz.slop.bosses.client.aveline.AvelineMotes;
import io.github.virtuouz.slop.bosses.client.beam.ClientBeams;
import io.github.virtuouz.slop.bosses.client.beast.BeastPainters;
import io.github.virtuouz.slop.bosses.client.bula.BulaPainters;
import io.github.virtuouz.slop.bosses.client.called.CreatureRenderer;
import io.github.virtuouz.slop.bosses.client.called.PortalRenderer;
import io.github.virtuouz.slop.bosses.client.giant.ClientGiants;
import io.github.virtuouz.slop.bosses.client.hole.HoleClient;
import io.github.virtuouz.slop.bosses.client.morwenna.RingsPainter;
import io.github.virtuouz.slop.bosses.client.possession.ClientPossession;
import io.github.virtuouz.slop.bosses.client.render.BoltRenderer;
import io.github.virtuouz.slop.bosses.client.render.BossRenderers;
import io.github.virtuouz.slop.bosses.client.render.EmberBallRenderer;
import io.github.virtuouz.slop.bosses.client.render.PillarRenderer;
import io.github.virtuouz.slop.bosses.client.render.VeilThreadRenderer;
import io.github.virtuouz.slop.bosses.client.scene.BossPresenters;
import io.github.virtuouz.slop.bosses.client.shatter.ClientBreaks;
import io.github.virtuouz.slop.bosses.client.sky.SkyClient;
import io.github.virtuouz.slop.bosses.client.wound.WoundPainter;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import io.github.virtuouz.slop.bosses.morwenna.Spells;
import io.github.virtuouz.slop.bosses.net.JoinCheck;
import io.github.virtuouz.slop.bosses.net.ShakeMessage;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.entity.NoopRenderer;

public final class SlopBossesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSettings.load();
        BossEggLooks.register();
        SkyShardLook.register();
        ForceFieldClient.register();
        ClientPossession.register();
        BossPresenters.register();
        ClientBeams.register();
        ClientBreaks.register();
        HoleClient.register();
        SkyClient.register();
        ClientGiants.register();
        EntityRendererRegistry.register(Bolts.type(), BoltRenderer::new);
        EntityRendererRegistry.register(Bosses.partType(), NoopRenderer::new);
        EntityRendererRegistry.register(Pillars.type(), PillarRenderer::new);
        EntityRendererRegistry.register(Spells.ember(), EmberBallRenderer::new);
        EntityRendererRegistry.register(Spells.thread(), VeilThreadRenderer::new);
        EntityRendererRegistry.register(AttackEffects.type(), AttackEffectRenderer::new);
        EntityRendererRegistry.register(CalledMobs.creature(), CreatureRenderer::new);
        EntityRendererRegistry.register(CalledMobs.portal(), PortalRenderer::new);
        AvelineMotes.register();
        BulaPainters.register();
        WoundPainter.register();
        BeastPainters.register();
        RingsPainter.register();
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> LargeEntities.add(entity));
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> LargeEntities.remove(entity));
        ClientPlayNetworking.registerGlobalReceiver(
                ShakeMessage.TYPE,
                (message, context) -> Shake.start(message.strength(), message.ticks()));
        // The classes that draw need GeckoLib, so they are only touched with it.
        if (FabricLoader.getInstance().isModLoaded("geckolib")) {
            BossRenderers.register();
            // Saying that this game can receive it is all it takes to be let in.
            ClientConfigurationNetworking.registerGlobalReceiver(
                    JoinCheck.TYPE, (payload, context) -> {});
        } else {
            SlopBosses.LOGGER.warn(
                    "GeckoLib is missing: bosses can't be drawn, and servers with"
                            + " them turn this game away");
            Bosses.kinds()
                    .forEach(kind ->
                            EntityRendererRegistry.register(
                                    Bosses.type(kind.name()), NoopRenderer::new));
            EntityRendererRegistry.register(Bosses.propType(), NoopRenderer::new);
            FollowerKinds.kinds()
                    .forEach(kind ->
                            EntityRendererRegistry.register(
                                    FollowerKinds.type(kind.name()), NoopRenderer::new));
        }
    }
}
