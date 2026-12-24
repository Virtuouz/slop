package io.github.virtuouz.slop.tooltips.client;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;

/** A name that needed more than one line. */
record NameTooltip(List<ClientTooltipComponent> lines) implements ClientTooltipComponent {
    @Override
    public int getHeight() {
        return lines.stream().mapToInt(ClientTooltipComponent::getHeight).sum();
    }

    @Override
    public int getWidth(Font font) {
        return lines.stream().mapToInt(line -> line.getWidth(font)).max().orElse(0);
    }

    @Override
    public void renderText(
            Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
        for (ClientTooltipComponent line : lines) {
            line.renderText(font, x, y, matrix, buffers);
            y += line.getHeight();
        }
    }
}
