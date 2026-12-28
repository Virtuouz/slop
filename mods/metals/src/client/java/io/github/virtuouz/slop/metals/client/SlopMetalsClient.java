package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.metals.impl.MetalsSettings;
import io.github.virtuouz.slop.metals.impl.NetherFiredMenu;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;

public final class SlopMetalsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SettingsReceiver.register(MetalsSettings.synced());
        MenuScreens.register(NetherFiredMenu.TYPE, NetherFiredScreen::new);
        OreLook.register();
    }
}
