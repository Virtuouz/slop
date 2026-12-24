package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.JoinCheck;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;

public final class SlopCombatClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // A receiver is what tells the server that this game has the engine.
        ClientConfigurationNetworking.registerGlobalReceiver(
                JoinCheck.TYPE, (payload, context) -> {});
        // First, so that its clock has moved on when a swing or roll starts in the same tick.
        PlayerPoses.register();
        StaminaBar bar = StaminaBar.register();
        // First, so that its hold on the attack key comes before the swings'.
        ClientBlocks.register(bar);
        ClientSwings swings = ClientSwings.register(bar);
        ClientBlocks.follow(swings);
        ClientRolls.register(bar, swings);
        ClientStagger.register();
    }
}
