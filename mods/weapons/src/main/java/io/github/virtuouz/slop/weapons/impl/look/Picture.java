package io.github.virtuouz.slop.weapons.impl.look;

/**
 * A square picture row by row from the top left: ARGB colors, 0 where empty, each pixel's thickness
 * in 32nds of the item, and whether it shines in the dark.
 */
public record Picture(int size, int[] colors, int[] depths, boolean[] glow) {}
