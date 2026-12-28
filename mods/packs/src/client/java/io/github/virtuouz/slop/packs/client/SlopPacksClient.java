package io.github.virtuouz.slop.packs.client;

import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.packs.impl.Messages;
import io.github.virtuouz.slop.packs.impl.PackItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import org.lwjgl.glfw.GLFW;

public final class SlopPacksClient implements ClientModInitializer {
    static final KeyMapping OPEN =
            new KeyMapping("key.slop_packs.open", GLFW.GLFW_KEY_B, "key.categories.slop_packs");

    @Override
    public void onInitializeClient() {
        ClientSettings.load();
        KeyBindingHelper.registerKeyBinding(OPEN);
        SettingsReceiver.register(Messages.shared());
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Worn.TYPE, (message, context) -> SeenPacks.put(message));
        // What the player chose may have been changed on another server, or in the file.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, game) -> tellLook());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, game) -> SeenPacks.clear());
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            while (OPEN.consumeClick()) {
                if (game.player != null && ClientPlayNetworking.canSend(Messages.Open.TYPE)) {
                    ClientPlayNetworking.send(new Messages.Open());
                }
            }
        });
        MenuScreens.register(PackItems.MENU, PackScreen::new);
        PackModels.register();
        PackItemRenderer.register();
        PackLayer.register();
        FullPackLine.register();
    }

    static void tellLook() {
        if (ClientPlayNetworking.canSend(Messages.Choose.TYPE)) {
            ClientPlayNetworking.send(new Messages.Choose(ClientSettings.get().look()));
        }
    }
}
