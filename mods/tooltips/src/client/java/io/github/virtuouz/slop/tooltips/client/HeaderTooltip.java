package io.github.virtuouz.slop.tooltips.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** A styled tooltip's name, with the item shown large beside it if the style says so. */
record HeaderTooltip(ClientTooltipComponent name, ItemStack picture, int minWidth)
        implements ClientTooltipComponent {
    private static final int PICTURE = 32;
    static final int BESIDE = PICTURE + 4;

    @Override
    public int getHeight() {
        return picture.isEmpty() ? name.getHeight() : Math.max(PICTURE + 4, name.getHeight());
    }

    @Override
    public int getWidth(Font font) {
        return Math.max(minWidth, name.getWidth(font) + (picture.isEmpty() ? 0 : BESIDE));
    }

    @Override
    public void renderText(
            Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
        if (picture.isEmpty()) {
            name.renderText(font, x, y, matrix, buffers);
        } else {
            name.renderText(
                    font, x + BESIDE, y + (getHeight() - name.getHeight()) / 2, matrix, buffers);
        }
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        if (picture.isEmpty()) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + 1, 0);
        graphics.pose().scale(PICTURE / 16F, PICTURE / 16F, 1);
        graphics.renderItem(picture, 0, 0);
        graphics.pose().popPose();
    }
}
