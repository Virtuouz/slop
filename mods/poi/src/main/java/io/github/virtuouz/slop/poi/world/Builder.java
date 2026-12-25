package io.github.virtuouz.slop.poi.world;

/**
 * Turns a plan into blocks. Called once for every chunk a place reaches, on world generation
 * threads, so it keeps nothing between calls.
 */
public interface Builder {
    /**
     * Draws the part of the place the canvas covers. What is drawn at a spot must depend only on
     * the place and that spot, never on the canvas or on random numbers of an earlier call.
     */
    void build(Prepared place, Canvas canvas);
}
