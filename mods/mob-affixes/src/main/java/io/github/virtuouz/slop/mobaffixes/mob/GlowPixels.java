package io.github.virtuouz.slop.mobaffixes.mob;

import java.util.function.BiPredicate;

/** Which parts of a glow picture have anything to show. */
public final class GlowPixels {
    // Coordinates that are meant to be on the edge of a pixel may be a hair over it.
    private static final float SLACK = 0.001F;

    private final int width;
    private final int height;
    private final boolean[] lit;

    /**
     * @param lit whether the pixel at x and y shows anything
     */
    public GlowPixels(int width, int height, BiPredicate<Integer, Integer> lit) {
        this.width = width;
        this.height = height;
        this.lit = new boolean[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                this.lit[y * width + x] = lit.test(x, y);
            }
        }
    }

    /** Whether a face with its corners in this part of the picture, from 0 to 1, shows any. */
    public boolean any(float left, float top, float right, float bottom) {
        int endX = Math.min(width, (int) Math.ceil(right * width - SLACK));
        int endY = Math.min(height, (int) Math.ceil(bottom * height - SLACK));
        for (int y = Math.max(0, (int) (top * height + SLACK)); y < endY; y++) {
            for (int x = Math.max(0, (int) (left * width + SLACK)); x < endX; x++) {
                if (lit[y * width + x]) {
                    return true;
                }
            }
        }
        return false;
    }
}
