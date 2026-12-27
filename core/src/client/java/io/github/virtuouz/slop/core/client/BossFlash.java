package io.github.virtuouz.slop.core.client;

import net.minecraft.client.renderer.texture.OverlayTexture;

/** One spare pixel in the red half of the game's overlay. Ordinary hits use row 3. */
public final class BossFlash {
    private static final int X = 15;
    private static final int Y = 7;

    private BossFlash() {}

    /** The shader uses alpha for the share of the original texture that stays visible. */
    public static int pixel(int x, int y, int color) {
        if (x != X || y != Y) {
            return color;
        }
        int alpha = ((color >>> 24) + 255) / 2;
        return (color & 0xffffff) | (alpha << 24);
    }

    public static int overlay(int original) {
        return (original >>> 16) == OverlayTexture.RED_OVERLAY_V
                ? OverlayTexture.pack(X, Y)
                : original;
    }
}
