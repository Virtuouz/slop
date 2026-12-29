package io.github.virtuouz.slop.graves.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** A small dark button with the flame on it. */
final class InventoryButton extends AbstractButton {
    static final int SIZE = 18;

    private final Runnable press;

    InventoryButton(Runnable press) {
        super(0, 0, SIZE, SIZE, Component.translatable("screen.slop_graves.button"));
        this.press = press;
        setTooltip(Tooltip.create(getMessage()));
    }

    @Override
    public void onPress() {
        press.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(getX(), getY(), getX() + width, getY() + height, Palette.BACK);
        graphics.renderOutline(
                getX(), getY(), width, height, isHoveredOrFocused() ? Palette.BONE : Palette.EDGE);
        Flame.draw(graphics, getX() + 5, getY() + 2, Flame.Kind.PALE, 1);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
