package io.github.virtuouz.slop.weapons.impl.look;

/**
 * A square picture row by row from the top left: ARGB colors, 0 where empty, each pixel's thickness
 * in pixels of the full drawing, and whether it shines in the dark.
 */
public record Picture(int size, int[] colors, int[] depths, boolean[] glow) {}
