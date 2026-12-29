package io.github.virtuouz.slop.biomes.growth.shape;

/** What a block of a thing is for. The file says which block that is. */
public enum Role {
    /** The trunk and its branches. */
    WOOD,
    ROOT,
    ROCK,
    SLAB,
    /** Takes the place of the uppermost blocks of wood or rock. */
    TOP,
    /** Of a piece built by hand. */
    PIECE,
    BED,
    /** The land's own uppermost block, laid lower than it was. */
    TURF,
    BANK,
    LEAF,
    /** Hangs from something. */
    STRAND,
    /** The lowest of a strand. */
    TIP,
    /** Lies on something. */
    COVER,
    PLANT,
    CENTER,
    /** Of a wing or a cocoon. Its number says which {@link Paint}. */
    PAINT,
    /** Takes the place of the land's own uppermost block. */
    SOIL,
    FLUID,
    /** Room that is kept free, also in the ground. */
    AIR;

    private static final Role[] ALL = values();

    static Role of(int number) {
        return ALL[number];
    }

    /** Whether one can stand on it, and other parts hold on to it. */
    public boolean solid() {
        return compareTo(LEAF) < 0;
    }
}
