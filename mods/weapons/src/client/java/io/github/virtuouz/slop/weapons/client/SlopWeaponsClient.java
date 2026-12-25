package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.weapons.impl.Details;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

public final class SlopWeaponsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Question marks over the anvil's result while a re-roll isn't rolled yet.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AnvilScreen anvil) {
                ScreenEvents.afterRender(screen)
                        .register((shown, graphics, mouseX, mouseY, delta) ->
                                questionMarks(client, anvil.getMenu(), graphics, shown));
            }
        });
        MenuScreens.register(Workbench.MENU, WorkbenchScreen::new);
        GemVisuals.register();
        OtherTooltips.register();
        WeaponModels.register();
        Network.viewer(() -> Minecraft.getInstance().player);
        if (FabricLoader.getInstance().isModLoaded("slop_tooltips")) {
            SlopTooltipsSupport.register();
        } else {
            // Vanilla draws a line as long as it is, off the screen if need be.
            Details.wrapWith(LineWrap::wrap);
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
        ClientPlayNetworking.registerGlobalReceiver(
                Network.Settings.TYPE, (settings, context) -> Network.receive(settings));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Network.receive(null));
    }

    private static void questionMarks(
            Minecraft client, AnvilMenu menu, GuiGraphics graphics, Screen screen) {
        Slot result = menu.getSlot(AnvilMenu.RESULT_SLOT);
        if (!result.getItem().has(WeaponComponent.PREVIEW)) {
            return;
        }
        // The anvil's screen is 176 by 166, in the middle.
        int x = (screen.width - 176) / 2 + result.x + 8;
        int y = (screen.height - 166) / 2 + result.y + 4;
        graphics.pose().pushPose();
        // Above the item, below tooltips.
        graphics.pose().translate(0, 0, 300);
        graphics.drawCenteredString(client.font, "???", x, y, 0xFFFF55);
        graphics.pose().popPose();
    }
}
