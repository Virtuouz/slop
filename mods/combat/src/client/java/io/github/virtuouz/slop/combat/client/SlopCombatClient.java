package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.client.ability.AbilitySigns;
import io.github.virtuouz.slop.combat.client.ability.ClientAbilities;
import io.github.virtuouz.slop.combat.client.camera.CombatCamera;
import io.github.virtuouz.slop.combat.client.effect.MoveTrails;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.client.pose.Animations;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.client.pose.BodyFiles;
import io.github.virtuouz.slop.combat.client.pose.Clips;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.JoinCheck;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.net.DualSettingsMessage;
import io.github.virtuouz.slop.core.client.Limbs;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

public final class SlopCombatClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        io.github.virtuouz.slop.combat.client.effect.Chains.heldLinks(
                io.github.virtuouz.slop.combat.client.effect.FlailHands.ITEM);
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
                (g, delta) -> WoundTint.draw(g));
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(
                WoundTint::ribs);
        ClientSettings.load();
        CombatCamera.register();
        Animations.register();
        BodyFiles.register();
        Clips.register();
        // A receiver is what tells the server that this game has the engine.
        ClientConfigurationNetworking.registerGlobalReceiver(
                JoinCheck.TYPE, (payload, context) -> {});
        ClientPlayNetworking.registerGlobalReceiver(
                DualSettingsMessage.TYPE, (message, context) -> Overrides.synced(message.json()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Overrides.forget());
        // First, so that their clocks have moved on when a swing or roll starts in the same tick.
        ClientRuns.register();
        ClientAbilities.register();
        AbilitySigns.register();
        MoveKeys.provide(OwnMove::send);
        Limbs.provide(Bending.JOINTS);
        PlayerPoses.register();
        StaminaBar bar = StaminaBar.register();
        // First, so that its hold on the attack key comes before the swings'.
        ClientBlocks.register(bar);
        ClientSwings swings = ClientSwings.register(bar);
        ClientBlocks.follow(swings);
        ClientRolls.register(bar, swings);
        StackPips.register();
        ClientStagger.register();
        OpenSign.register();
        io.github.virtuouz.slop.combat.client.knight.KnightBody.register();
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(
                WallEdge::draw);
        ShieldFrames.register();
        MovePoses.register();
        io.github.virtuouz.slop.combat.client.pose.DrawnChain.register();
        MoveTrails.register();
        if (FabricLoader.getInstance().isModLoaded("slop_titles")) {
            SlopTitlesSupport.register();
        }
    }
}
