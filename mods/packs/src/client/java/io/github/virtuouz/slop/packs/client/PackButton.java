package io.github.virtuouz.slop.packs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A leather tab. One that can't be pressed is the chosen one. */
final class PackButton extends Button {
    static final int WIDE = 64;
    static final int HIGH = 13;

    // In the window's picture, one below the other: as it is, under the mouse, chosen.
    private static final int TOP = 160;
    private static final int STEP = 14;
    private static final int TEXT = 0xE0D8C8;
    private static final int BRIGHT = 0xFFF6E0;
    private static final int CHOSEN = 0xF0CF7E;

    PackButton(int x, int y, Component text, OnPress press) {
        super(x, y, WIDE, HIGH, text, press, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int state = !active ? 2 : isHoveredOrFocused() ? 1 : 0;
        graphics.blit(PackScreen.PICTURE, getX(), getY(), 0, TOP + state * STEP, WIDE, HIGH);
        graphics.drawCenteredString(
                Minecraft.getInstance().font,
                getMessage(),
                getX() + WIDE / 2,
                getY() + 3,
                state == 2 ? CHOSEN : state == 1 ? BRIGHT : TEXT);
    }
}
