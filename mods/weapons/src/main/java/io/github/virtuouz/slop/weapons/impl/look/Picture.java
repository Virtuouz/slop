package io.github.virtuouz.slop.weapons.impl.look;

/**
 * A square picture row by row from the top left: ARGB colors, 0 where empty, and each pixel's
 * thickness in 32nds of the item.
 */
public record Picture(int size, int[] colors, int[] depths) {}
