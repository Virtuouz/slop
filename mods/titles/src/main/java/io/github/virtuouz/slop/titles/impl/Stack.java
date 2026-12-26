package io.github.virtuouz.slop.titles.impl;

import java.util.List;

/**
 * Shares the top of the screen among boss bars. Pictures only look right if each of their pixels is
 * a whole number of the screen's, so a bar gets smaller in such steps.
 */
public final class Stack {
    /**
     * @param width in pixels of its pictures
     * @param height the same, or in pixels of the interface for one that keeps its size
     * @param fixed whether it keeps its size, as the game's own bars do
     */
    public record Block(int width, int height, boolean fixed) {}

    /**
     * @param pixels how many of the screen's pixels one of the picture's takes
     * @param y where it begins, in pixels of the interface
     */
    public record Place(int pixels, double y) {}

    private Stack() {}

    /**
     * @param from where the first may begin
     * @param room how much height there is, and {@code across} how much width
     * @param scale how many of the screen's pixels one of the interface's takes
     * @param wanted how many one of a picture's should take
     */
    public static List<Place> fit(
            List<Block> blocks, double from, double room, double across, int scale, int wanted) {
        int[] pixels = new int[blocks.size()];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = Math.max(1, wanted);
            while (pixels[i] > 1 && blocks.get(i).width * pixels[i] > across * scale) {
                pixels[i]--;
            }
        }
        // The lowest of the largest ones gives way first.
        while (total(blocks, pixels, scale) > room) {
            int next = -1;
            for (int i = 0; i < pixels.length; i++) {
                if (!blocks.get(i).fixed
                        && pixels[i] > 1
                        && (next < 0 || pixels[i] >= pixels[next])) {
                    next = i;
                }
            }
            if (next < 0) {
                break;
            }
            pixels[next]--;
        }
        // If even that isn't enough they overlap: better than one that nobody sees.
        double squeeze = Math.min(1, room / Math.max(1, total(blocks, pixels, scale)));
        double y = from;
        var places = new java.util.ArrayList<Place>();
        for (int i = 0; i < pixels.length; i++) {
            places.add(new Place(pixels[i], y));
            y += height(blocks.get(i), pixels[i], scale) * squeeze;
        }
        return places;
    }

    private static double total(List<Block> blocks, int[] pixels, int scale) {
        double sum = 0;
        for (int i = 0; i < pixels.length; i++) {
            sum += height(blocks.get(i), pixels[i], scale);
        }
        return sum;
    }

    private static double height(Block block, int pixels, int scale) {
        return block.fixed ? block.height : block.height * (double) pixels / scale;
    }
}
