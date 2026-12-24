package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.JoinCheck;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;

public final class SlopCombatClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // A receiver is what tells the server that this game has the engine.
        ClientConfigurationNetworking.registerGlobalReceiver(
                JoinCheck.TYPE, (payload, context) -> {});
        StaminaBar bar = StaminaBar.register();
        ClientRolls.register(bar, ClientSwings.register(bar));
    }
}
