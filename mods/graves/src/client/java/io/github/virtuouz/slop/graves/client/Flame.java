package io.github.virtuouz.slop.graves.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

/** The grave's flame, small: it burns upside down and never stands still. */
final class Flame {
    static final int WIDTH = 9;
    static final int HEIGHT = 15;

    /** Dark rim, body, heart. */
    enum Kind {
        PALE(0xFF4F6A62, 0xFFB9CDB5, 0xFFEEF4E2),
        ASH(0xFF3B3B3D, 0xFF8A8A88, 0xFFC9C9C4),
        GOLD(0xFF8A5A24, 0xFFF0C66B, 0xFFFFF3CF);

        final int rim;
        final int body;
        final int heart;

        Kind(int rim, int body, int heart) {
            this.rim = rim;
            this.body = body;
            this.heart = heart;
        }
    }

    // How far each column hangs, and where it starts.
    private static final int[] HANGS = {4, 7, 6, 10, 12, 9, 10, 6, 4};
    private static final int[] TOPS = {3, 1, 0, 0, 0, 0, 0, 1, 3};

    private Flame() {}

    /**
     * @param seed so that two flames don't move together
     */
    static void draw(GuiGraphics graphics, int x, int y, Kind kind, int seed) {
        double time = (Util.getMillis() % 100_000) / 130.0 + seed * 2.3;
        for (int i = 0; i < WIDTH; i++) {
            double sway = Math.sin(time + i * 1.9) + Math.sin(time * 0.6 + i * 0.8);
            int end = Math.min(HEIGHT, Math.max(TOPS[i] + 2, HANGS[i] + (int) Math.round(sway)));
            graphics.fill(x + i, y + TOPS[i], x + i + 1, y + end, kind.rim);
            if (i > 0 && i < WIDTH - 1 && end - 1 > TOPS[i] + 1) {
                graphics.fill(x + i, y + TOPS[i] + 1, x + i + 1, y + end - 1, kind.body);
            }
            if (i > 2 && i < 6) {
                graphics.fill(x + i, y + 2, x + i + 1, y + 6 + (i == 4 ? 1 : 0), kind.heart);
            }
        }
        // A drop that falls from it, again and again.
        double fall = (time * 0.12) % 1;
        int drop = x + 2 + seed % 3 * 2;
        graphics.fill(
                drop, y + 9 + (int) (fall * 6), drop + 1, y + 10 + (int) (fall * 6), kind.body);
    }
}
