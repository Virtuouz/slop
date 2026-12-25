package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.impl.gear.AnvilRerolls;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;

/** Question marks over the anvil's result while a re-roll isn't rolled yet. */
final class AnvilMarks {
    private AnvilMarks() {}

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AnvilScreen anvil) {
                ScreenEvents.afterRender(screen)
                        .register((shown, graphics, mouseX, mouseY, delta) ->
                                draw(client, anvil.getMenu(), graphics, shown));
            }
        });
    }

    private static void draw(
            Minecraft client, AnvilMenu menu, GuiGraphics graphics, Screen screen) {
        Slot result = menu.getSlot(AnvilMenu.RESULT_SLOT);
        if (AnvilRerolls.pending(result.getItem()).isEmpty()) {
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
