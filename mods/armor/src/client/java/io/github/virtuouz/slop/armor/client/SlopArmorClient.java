package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.client.gem.GemControls;
import io.github.virtuouz.slop.armor.client.gem.GemLayer;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorSettings;
import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.armor.impl.ArmorWorkbench;
import io.github.virtuouz.slop.core.client.BenchScreen;
import io.github.virtuouz.slop.core.client.ResultSlots;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

public final class SlopArmorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ArmorTooltip.viewer(() -> Minecraft.getInstance().player);
        ArmorRegistries.client(() -> {
            var level = Minecraft.getInstance().level;
            return level == null ? null : level.registryAccess();
        });
        BenchScreen.register(ArmorWorkbench.MENU, SlopArmor.id("textures/gui/armor_workbench.png"));
        SettingsReceiver.register(ArmorSettings.synced());
        GemLayer.register();
        GemControls.register();
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (context.registries() != null && !lines.isEmpty()) {
                lines.addAll(
                        1, ArmorTooltip.lines(stack, context.registries(), ResultSlots.of(stack)));
            }
        });
        if (FabricLoader.getInstance().isModLoaded("slop_tooltips")) {
            SlopTooltipsSupport.register();
        }
    }
}
