package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.MetalsSettings;
import io.github.virtuouz.slop.metals.impl.NetherFiredMenu;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class SlopMetalsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SettingsReceiver.register(MetalsSettings.synced());
        MenuScreens.register(NetherFiredMenu.TYPE, NetherFiredScreen::new);
        // Their pictures lie over the game's own stone, whatever resource pack that comes from.
        for (String ore :
                List.of("tin_ore", "deepslate_tin_ore", "silver_ore", "deepslate_silver_ore")) {
            BlockRenderLayerMap.INSTANCE.putBlock(
                    BuiltInRegistries.BLOCK.get(SlopMetals.id(ore)), RenderType.cutoutMipped());
        }
    }
}
