package io.github.virtuouz.slop.tooltips.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;

/** The line under a scrolled tooltip that says where it is. */
record FooterTooltip(ClientTooltipComponent text, int width) implements ClientTooltipComponent {
    @Override
    public int getHeight() {
        return text.getHeight();
    }

    @Override
    public int getWidth(Font font) {
        return Math.max(width, text.getWidth(font));
    }

    @Override
    public void renderText(
            Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
        text.renderText(font, x, y, matrix, buffers);
    }
}
