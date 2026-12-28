package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.impl.Heat;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Says in a furnace's screen that it isn't hot enough for what lies in it, and which one is. */
public final class HeatHint {
    // The free place under the arrow and the result, right of the fuel.
    private static final int RIGHT = 169;
    private static final int TOP = 61;
    private static final int WIDTH = 92;
    private static final int COLOR = 0xFF9C1F14;

    private Optional<Block> needed = Optional.empty();

    public void tick(AbstractFurnaceMenu menu, Level level) {
        needed = Heat.missing(menu, level);
    }

    public void draw(GuiGraphics graphics, Font font, int left, int top) {
        if (needed.isEmpty()) {
            return;
        }
        List<Component> lines =
                List.of(
                        Component.translatable("message.slop_metals.not_hot_enough"),
                        Component.translatable(
                                "message.slop_metals.needs_furnace", needed.get().getName()));
        for (int i = 0; i < lines.size(); i++) {
            int width = font.width(lines.get(i));
            // Other languages may need more room than there is.
            float scale = Math.min(1, (float) WIDTH / width);
            graphics.pose().pushPose();
            graphics.pose()
                    .translate(
                            left + RIGHT - width * scale, top + TOP + 10 * i + 4 * (1 - scale), 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, lines.get(i), 0, 0, COLOR, false);
            graphics.pose().popPose();
        }
    }
}
