package io.github.virtuouz.slop.tooltips.impl;

/** Keeps a tooltip and its frame inside the window. */
public final class Placement {
    /** How far vanilla's frame reaches beyond the content. */
    public static final int FRAME = 4;

    private Placement() {}

    /**
     * Moves a position along one axis as little as needed. Content that is too large for the window
     * starts at the top or left, where its name is.
     */
    public static int clamp(int position, int size, int window) {
        return clamp(position, size, window, FRAME, FRAME);
    }

    /** Like the one above, for a frame that reaches further before or after the content. */
    public static int clamp(int position, int size, int window, int before, int after) {
        return Math.max(before, Math.min(position, window - after - size));
    }
}
