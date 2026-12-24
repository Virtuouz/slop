package io.github.virtuouz.slop.weapons.impl.look;

/**
 * The colors a material gives a weapon, from dark outline to shine, all made from one color as in
 * {@code art/pix.mjs}.
 *
 * @param fleck spots such as rust, or the shadow's color without any
 */
public record MaterialColors(int[] ramp, int fleck) {
    // The grays the scripts draw material pixels in, and the one for flecks.
    private static final int[] GRAYS = {40, 90, 140, 190, 240};
    private static final int FLECK = 115;

    private static final int DARK = 0x0E0A12;
    private static final int SHINE = 0xFFFAEB;

    public static MaterialColors of(int color) {
        int[] ramp = {
            mix(DARK, color, 0.14),
            mix(DARK, color, 0.36),
            mix(DARK, color, 0.6),
            mix(DARK, color, 0.84),
            mix(color, SHINE, 0.25)
        };
        return new MaterialColors(ramp, ramp[1]);
    }

    public MaterialColors withFleck(int color) {
        return new MaterialColors(ramp, color);
    }

    /** A gray pixel takes the material's color; any other stays as drawn. */
    int color(int drawn) {
        int red = drawn >> 16 & 255;
        if (red != (drawn >> 8 & 255) || red != (drawn & 255)) {
            return drawn;
        }
        if (red == FLECK) {
            return 0xFF000000 | fleck;
        }
        int nearest = 0;
        for (int i = 1; i < GRAYS.length; i++) {
            if (Math.abs(GRAYS[i] - red) < Math.abs(GRAYS[nearest] - red)) {
                nearest = i;
            }
        }
        return 0xFF000000 | ramp[nearest];
    }

    private static int mix(int from, int to, double part) {
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 255;
            int b = to >> shift & 255;
            color |= (int) Math.round(a + (b - a) * part) << shift;
        }
        return color;
    }
}
