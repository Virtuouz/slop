package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.impl.MenuMessages;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

/** The ways into the menu of deaths: a key, and a button in the inventory. */
final class DeathsMenu {
    static final KeyMapping KEY =
            new KeyMapping("key.slop_graves.menu", GLFW.GLFW_KEY_H, "key.categories.slop_graves");

    // Where the game's own inventory has nothing: below the crafting result, right of the recipe
    // book's button.
    private static final int BUTTON_X = 150;
    private static final int BUTTON_Y = 61;

    private DeathsMenu() {}

    static void register() {
        KeyBindingHelper.registerKeyBinding(KEY);
        ClientPlayNetworking.registerGlobalReceiver(
                MenuMessages.Listing.TYPE,
                (message, context) -> {
                    if (context.client().screen instanceof DeathsScreen menu) {
                        menu.told(message);
                    }
                });
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            while (KEY.consumeClick()) {
                if (game.player != null && server()) {
                    game.setScreen(new DeathsScreen(false));
                }
            }
        });
        ScreenEvents.AFTER_INIT.register((game, screen, width, height) -> {
            // In creative mode this screen only makes way for another.
            if (screen instanceof InventoryScreen inventory && server()) {
                InventoryButton button = new InventoryButton(() -> open(game, inventory));
                place(button, inventory);
                Screens.getButtons(screen).add(button);
                // Opening the recipe book moves the inventory aside.
                ScreenEvents.beforeRender(screen)
                        .register((shown, graphics, x, y, delta) -> place(button, inventory));
            }
        });
    }

    /** Whether the server has the mod and answers. */
    private static boolean server() {
        return ClientPlayNetworking.canSend(MenuMessages.Ask.TYPE);
    }

    private static void place(InventoryButton button, InventoryScreen screen) {
        int left = screen.getRecipeBookComponent().updateScreenPosition(screen.width, 176);
        button.setPosition(left + BUTTON_X, (screen.height - 166) / 2 + BUTTON_Y);
    }

    private static void open(Minecraft game, InventoryScreen inventory) {
        // What hangs on the cursor would be put away or dropped.
        if (game.player == null || !inventory.getMenu().getCarried().isEmpty()) {
            return;
        }
        // Closed as always, so that the server puts the crafting grid away too.
        game.player.closeContainer();
        game.setScreen(new DeathsScreen(true));
    }
}
