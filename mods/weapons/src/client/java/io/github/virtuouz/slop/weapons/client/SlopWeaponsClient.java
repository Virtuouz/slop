package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import org.lwjgl.glfw.GLFW;

public final class SlopWeaponsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(Workbench.MENU, WorkbenchScreen::new);
        GemVisuals.register();
        Network.viewer(() -> Minecraft.getInstance().player);
        KeyMapping skill =
                KeyBindingHelper.registerKeyBinding(
                        new KeyMapping(
                                "key.slop_weapons.skill",
                                InputConstants.Type.KEYSYM,
                                GLFW.GLFW_KEY_V,
                                "key.categories.slop_weapons"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (skill.consumeClick()) {
                if (ClientPlayNetworking.canSend(Network.Skill.TYPE)) {
                    ClientPlayNetworking.send(new Network.Skill());
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(
                Network.Settings.TYPE, (settings, context) -> Network.receive(settings));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Network.receive(null));
    }
}
