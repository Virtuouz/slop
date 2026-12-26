package io.github.virtuouz.slop.core.api.look;

/**
 * A square picture that becomes a model, row by row from the top left: ARGB colors, 0 where empty,
 * how thick each pixel is, and whether it shines in the dark. The thickness counts in pixels of the
 * picture, in smaller pictures than 32 in 32nds of the item.
 */
public record Picture(int size, int[] colors, int[] depths, boolean[] glow) {}
