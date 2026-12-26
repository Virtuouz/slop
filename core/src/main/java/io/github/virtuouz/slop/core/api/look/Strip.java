package io.github.virtuouz.slop.core.api.look;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Reads pictures from the pixels of a texture that has them one under another. */
public final class Strip {
    // As thick as the game makes its flat items.
    private static final int FLAT = 2;
    private static final int VISIBLE = 128;
    private static final int SOLID = 255;
    private static final int STEP = 32;

    private Strip() {}

    /**
     * @param argb row by row. An alpha from 128 to 254 marks a pixel that shines in the dark
     * @param depths the gray of each pixel is its thickness times 32, or null for flat ones
     */
    public static List<Picture> read(int width, int[] argb, int @Nullable [] depths) {
        int area = width * width;
        if (argb.length == 0 || argb.length % area != 0) {
            throw new IllegalArgumentException("Frames must be square, one under another");
        }
        if (depths != null && depths.length != argb.length) {
            throw new IllegalArgumentException("The thickness is of another size");
        }
        List<Picture> pictures = new ArrayList<>();
        for (int start = 0; start < argb.length; start += area) {
            int[] colors = new int[area];
            int[] thick = new int[area];
            boolean[] glow = new boolean[area];
            for (int i = 0; i < area; i++) {
                int pixel = argb[start + i];
                int alpha = pixel >>> 24;
                if (alpha >= VISIBLE) {
                    colors[i] = 0xFF000000 | pixel;
                    thick[i] =
                            depths == null ? FLAT : Math.max(1, (depths[start + i] & 255) / STEP);
                    glow[i] = alpha < SOLID;
                }
            }
            pictures.add(new Picture(width, colors, thick, glow));
        }
        return pictures;
    }
}
