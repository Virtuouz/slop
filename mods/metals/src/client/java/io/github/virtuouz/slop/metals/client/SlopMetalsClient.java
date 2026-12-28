package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.metals.impl.MetalsSettings;
import io.github.virtuouz.slop.metals.impl.NetherFiredMenu;
import io.github.virtuouz.slop.metals.impl.anvil.Anvils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

public final class SlopMetalsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SettingsReceiver.register(MetalsSettings.synced());
        ClientSettings.load();
        ShapeButtons.register();
        Hammering.register();
        EntityRendererRegistry.register(Anvils.workpiece(), WorkpieceRenderer::new);
        ParticleFactoryRegistry.getInstance().register(Anvils.spark(), SparkParticle.Provider::new);
        MenuScreens.register(NetherFiredMenu.TYPE, NetherFiredScreen::new);
        OreLook.register();
    }
}
