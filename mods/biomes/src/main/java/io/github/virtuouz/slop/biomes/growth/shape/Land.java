package io.github.virtuouz.slop.biomes.growth.shape;

/** The land around the foot of a thing, before anything grew. */
public interface Land {
    /** What {@link #at} says where there is no ground at all. */
    int NONE = -1000;

    /**
     * The height of the topmost block of the ground in a column. The foot is the first block above
     * the ground, at 0, so in the middle this is -1.
     */
    int at(int x, int z);

    /** How many blocks there are up to the ceiling. */
    int above();
}
