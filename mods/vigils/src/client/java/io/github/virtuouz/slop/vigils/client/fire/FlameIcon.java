package io.github.virtuouz.slop.vigils.client.fire;

import net.minecraft.client.gui.GuiGraphics;

/** A small flame for lists, which moves as those at the campfires do. */
public final class FlameIcon {
    private static final int TONGUE = 1;

    private FlameIcon() {}

    /** Seven wide and up to fourteen high. */
    public static void draw(GuiGraphics graphics, int x, int y, int seed) {
        int wide = FlamePicture.width(TONGUE, 1);
        int high = FlamePicture.height(TONGUE, 1);
        int row = Math.floorMod(seed, FlamePicture.VARIANTS) * FlamePicture.CELL_HEIGHT;
        graphics.blit(
                FlamePicture.get(),
                x,
                y,
                FlamePicture.cellX(TONGUE, 0),
                row,
                wide,
                high,
                FlamePicture.WIDTH,
                FlamePicture.HEIGHT);
    }

    /** What is left where none burns. */
    public static void ash(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y + 1, x + 7, y + 2, 0xFF3A3535);
        graphics.fill(x + 2, y, x + 5, y + 1, 0xFF504A48);
    }
}
