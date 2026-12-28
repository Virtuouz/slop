package io.github.virtuouz.slop.occupations.client;

import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.occupations.impl.LookSettings;
import net.fabricmc.api.ClientModInitializer;

/** Shows what mobs do for a living. Who doesn't have the mod sees the game's own mobs. */
public final class SlopOccupationsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SettingsReceiver.register(LookSettings.synced());
    }
}
