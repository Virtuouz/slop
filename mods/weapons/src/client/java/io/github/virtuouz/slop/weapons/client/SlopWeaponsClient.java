package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.core.client.BenchScreen;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public final class SlopWeaponsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BenchScreen.register(
                Workbench.MENU,
                ResourceLocation.fromNamespaceAndPath(
                        SlopWeapons.MOD_ID, "textures/gui/weapon_workbench.png"));
        GemVisuals.register();
        SpellLight.register();
        OtherTooltips.register();
        WeaponModels.register();
        BiterView.register();
        Network.viewer(() -> Minecraft.getInstance().player);
        if (FabricLoader.getInstance().isModLoaded("slop_tooltips")) {
            SlopTooltipsSupport.register();
        }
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
        SettingsReceiver.register(Network.settings());
    }
}
