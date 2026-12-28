package io.github.virtuouz.slop.biomes.growth.shape;

/** The parts of a thing that have blocks of their own beside those of its {@link Role}s. */
public enum Paint {
    /** Not painted. */
    NONE,
    MEMBRANE,
    VEIN,
    BORDER,
    RIM,
    /** The dark ring of an eye and what is in its middle. */
    PUPIL,
    IRIS,
    GLOW,
    /** Of an eye that sees nothing, instead of iris and glow. */
    BLIND,
    /** Of the body between the wings. */
    BAND,
    /** The ends of its feelers. */
    TIP,
    SILK,
    SILK_BAND,
    /** What is left in an open cocoon. */
    INSIDE,
    RING,
    RING_EDGE;

    private static final Paint[] ALL = values();

    public static Paint of(int number) {
        return ALL[number];
    }
}
