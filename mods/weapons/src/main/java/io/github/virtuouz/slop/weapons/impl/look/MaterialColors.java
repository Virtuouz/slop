package io.github.virtuouz.slop.weapons.impl.look;

/**
 * The colors a material gives a weapon, from dark outline to shine, all made from one color as in
 * {@code art/pix.mjs}.
 *
 * @param fleck spots such as rust, or the shadow's color without any
 * @param light the colors of the magic in it, from the rim to the white heart
 */
public record MaterialColors(int[] ramp, int fleck, int[] light) {
    // The grays the scripts draw material pixels in, and the one for flecks.
    private static final int[] GRAYS = {40, 90, 140, 190, 240};
    private static final int FLECK = 115;

    private static final int DARK = 0x0E0A12;
    private static final int SHINE = 0xFFFAEB;
    private static final int WHITE = 0xFFFFFF;

    // The purple all magic has unless its material says otherwise.
    private static final int[] PURPLE = beam(0xA84CF4);

    public static MaterialColors of(int color) {
        int[] ramp = {
            mix(DARK, color, 0.14),
            mix(DARK, color, 0.36),
            mix(DARK, color, 0.6),
            mix(DARK, color, 0.84),
            mix(color, SHINE, 0.25)
        };
        return new MaterialColors(ramp, ramp[1], PURPLE);
    }

    public int hookEdge() {
        int shine = ramp[4];
        return Math.max(shine >> 16, Math.max(shine >> 8 & 255, shine & 255)) < 150
                ? mix(shine, SHINE, 0.28)
                : shine;
    }

    public MaterialColors withFleck(int color) {
        return new MaterialColors(ramp, color, light);
    }

    public MaterialColors withLight(int color) {
        return new MaterialColors(ramp, fleck, beam(color));
    }

    private static int[] beam(int color) {
        return new int[] {
            mix(DARK, color, 0.4),
            mix(DARK, color, 0.7),
            color,
            mix(color, WHITE, 0.42),
            mix(color, WHITE, 0.86)
        };
    }

    /** Whether a pixel is drawn as light, in a gray without its green. It shines in the dark. */
    static boolean glows(int drawn) {
        int red = drawn >> 16 & 255;
        return red != 0 && red == (drawn & 255) && (drawn >> 8 & 255) == 0;
    }

    /** A gray pixel takes the material's color, a light one its light; others stay as drawn. */
    int color(int drawn) {
        int red = drawn >> 16 & 255;
        if (glows(drawn)) {
            return 0xFF000000 | light[step(red)];
        }
        if (red != (drawn >> 8 & 255) || red != (drawn & 255)) {
            return drawn;
        }
        if (red == FLECK) {
            return 0xFF000000 | fleck;
        }
        return 0xFF000000 | ramp[step(red)];
    }

    private static int step(int gray) {
        int nearest = 0;
        for (int i = 1; i < GRAYS.length; i++) {
            if (Math.abs(GRAYS[i] - gray) < Math.abs(GRAYS[nearest] - gray)) {
                nearest = i;
            }
        }
        return nearest;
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
