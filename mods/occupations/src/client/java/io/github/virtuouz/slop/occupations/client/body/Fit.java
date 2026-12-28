package io.github.virtuouz.slop.occupations.client.body;

/**
 * What a body and its load have to know of the armor over them.
 *
 * @param worn which boxes are there: a bit for a helmet (1), one that closes over the mouth (2), a
 *     chestplate (4), leggings (8), boots (16) and cloth of the armor's own behind the legs (32)
 * @param snout how far in front of the neck a closed helmet reaches, in pixels, backward positive
 * @param back how far behind the spine the chestplate reaches
 * @param front the same in front, below 0
 */
record Fit(int worn, float snout, float back, float front) {
    static final int HELMET = 1;
    static final int CLOSED = 2;
    static final int CHESTPLATE = 4;
    static final int LEGGINGS = 8;
    static final int BOOTS = 16;
    static final int CLOTH = 32;

    /** Of a body without armor. */
    static final float SKIN = 2.3F;

    /** How far in front of the neck something has to be to cover a mouth. */
    static final float MOUTH = -3;

    // A quarter of a pixel is not to be seen, and fewer bodies have to be made.
    private static final float STEP = 4;

    static final Fit BARE = new Fit(0, 0, SKIN, -SKIN);

    /** Rounded outward, so that nothing sinks into the armor. */
    Fit rounded() {
        return new Fit(
                worn,
                (float) Math.floor(snout * STEP) / STEP,
                (float) Math.ceil(back * STEP) / STEP,
                (float) Math.floor(front * STEP) / STEP);
    }

    boolean has(int bit) {
        return (worn & bit) != 0;
    }

    /** With another piece on top of these. */
    Fit with(Fit piece) {
        return new Fit(
                worn | piece.worn,
                Math.min(snout, piece.snout),
                Math.max(back, piece.back),
                Math.min(front, piece.front));
    }
}
