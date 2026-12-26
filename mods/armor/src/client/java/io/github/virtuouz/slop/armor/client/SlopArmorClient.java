package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.client.gem.GemControls;
import io.github.virtuouz.slop.armor.client.gem.GemLayer;
import io.github.virtuouz.slop.armor.client.shell.ShellGems;
import io.github.virtuouz.slop.armor.client.shell.ShellRenderer;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorSettings;
import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.armor.impl.ArmorWorkbench;
import io.github.virtuouz.slop.armor.impl.trim.CallHorse;
import io.github.virtuouz.slop.armor.impl.trim.TrimTooltip;
import io.github.virtuouz.slop.armor.impl.trim.TrimsMessage;
import io.github.virtuouz.slop.armor.impl.trim.WornTrims;
import io.github.virtuouz.slop.core.client.BenchScreen;
import io.github.virtuouz.slop.core.client.ResultSlots;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.SmithingTemplateItem;

public final class SlopArmorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ArmorTooltip.viewer(() -> Minecraft.getInstance().player);
        TrimTooltip.viewer(() -> Minecraft.getInstance().player);
        ArmorRegistries.client(() -> {
            var level = Minecraft.getInstance().level;
            return level == null ? null : level.registryAccess();
        });
        ShellRenderer.register();
        BenchScreen.register(ArmorWorkbench.MENU, SlopArmor.id("textures/gui/armor_workbench.png"));
        SettingsReceiver.register(ArmorSettings.synced());
        GemLayer.register();
        GemControls.register();
        ShellGems.register();
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (context.registries() != null && !lines.isEmpty()) {
                lines.addAll(
                        1, ArmorTooltip.lines(stack, context.registries(), ResultSlots.of(stack)));
                if (stack.getItem() instanceof SmithingTemplateItem) {
                    // Under the name of the pattern.
                    lines.addAll(
                            Math.min(2, lines.size()),
                            TrimTooltip.template(stack, context.registries()));
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(
                TrimsMessage.TYPE,
                (message, context) ->
                        WornTrims.receive(message, context.player().registryAccess()));
        EntityRendererRegistry.register(CallHorse.HORSE, PaleHorseRenderer::new);
        TrimKeys.register();
        TrimCompass.register();
        SensedMobs.register();
        OreSparks.register();
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> WornTrims.receive(null, null));
        if (FabricLoader.getInstance().isModLoaded("slop_tooltips")) {
            SlopTooltipsSupport.register();
        }
    }
}
