package io.github.virtuouz.slop.vigils.client.screen;

import io.github.virtuouz.slop.vigils.client.Noise;
import net.minecraft.client.gui.GuiGraphics;

/** A slab framed with rough stone, behind everything that is read here. */
final class Panel {
    static final int HOLE = 0xFF14100F;

    private static final int INSIDE = 0xFF2A2827;
    private static final int EDGE = 0xFF0C0A0A;
    private static final int[] FRAME = {0x403D39, 0x4A4641, 0x58544D, 0x4F4B45};

    private Panel() {}

    static void draw(GuiGraphics graphics, int x, int y, int wide, int high) {
        graphics.fill(x, y, x + wide, y + high, EDGE);
        for (int i = 0; i < wide - 2; i += 6) {
            stone(graphics, x + 1 + i, y + 1, Math.min(6, wide - 2 - i), 3, i);
            stone(graphics, x + 1 + i, y + high - 4, Math.min(6, wide - 2 - i), 3, i + 1);
        }
        for (int i = 0; i < high - 8; i += 6) {
            stone(graphics, x + 1, y + 4 + i, 3, Math.min(6, high - 8 - i), i + 2);
            stone(graphics, x + wide - 4, y + 4 + i, 3, Math.min(6, high - 8 - i), i + 3);
        }
        graphics.fill(x + 4, y + 4, x + wide - 4, y + high - 4, EDGE);
        graphics.fill(x + 5, y + 5, x + wide - 5, y + high - 5, INSIDE);
    }

    private static void stone(GuiGraphics graphics, int x, int y, int wide, int high, int seed) {
        int color = Noise.pick(FRAME, Noise.at(seed, 4, 2));
        graphics.fill(x, y, x + wide, y + high, 0xFF000000 | color);
    }
}
