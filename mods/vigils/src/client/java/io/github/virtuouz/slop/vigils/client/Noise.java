package io.github.virtuouz.slop.vigils.client;

/** Smooth chance, the same as in the scripts under {@code art/}, so that things look as drawn. */
public final class Noise {
    private Noise() {}

    /** From 0 to 1, always the same for the same numbers. */
    public static float at(int a, int b, int c) {
        int n = a * 374761393 + b * 668265263 + c * 1274126177;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFFFFFFL) / 4294967296F;
    }

    public static float smooth(double x, double y) {
        return smooth(x, y, 0);
    }

    /** From 0 to 1, changing softly along x and y. The layer picks another one. */
    public static float smooth(double x, double y, int layer) {
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        float u = soft((float) (x - left));
        float v = soft((float) (y - top));
        float above = mix(at(left, top, layer), at(left + 1, top, layer), u);
        float below = mix(at(left, top + 1, layer), at(left + 1, top + 1, layer), u);
        return mix(above, below, v);
    }

    private static float soft(float x) {
        return x * x * (3 - 2 * x);
    }

    /** How far x is between two edges, softly. */
    public static float step(double from, double to, double x) {
        return soft((float) Math.clamp((x - from) / (to - from), 0, 1));
    }

    public static float mix(float a, float b, float by) {
        return a + (b - a) * by;
    }

    /** Between two colors, each 0xRRGGBB. */
    public static int mixColor(int a, int b, float by) {
        int red = Math.round(mix(a >> 16 & 255, b >> 16 & 255, by));
        int green = Math.round(mix(a >> 8 & 255, b >> 8 & 255, by));
        int blue = Math.round(mix(a & 255, b & 255, by));
        return red << 16 | green << 8 | blue;
    }

    /** One of some colors, from the darkest at 0 to the brightest at 1. */
    public static int pick(int[] colors, double bright) {
        return colors[(int) Math.clamp(bright * colors.length, 0, colors.length - 1)];
    }

    /** As pictures want it. */
    public static int abgr(int color, int alpha) {
        return alpha << 24 | (color & 255) << 16 | color & 0xFF00 | color >> 16 & 255;
    }
}
