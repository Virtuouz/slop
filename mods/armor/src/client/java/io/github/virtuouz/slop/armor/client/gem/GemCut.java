package io.github.virtuouz.slop.armor.client.gem;

import org.joml.Vector3f;

/**
 * The outline of a cut stone: eight corners from the upper left round to the right, each from -1 to
 * 1, y down. The numbers are also in {@code art/gems.mjs}, which draws the items.
 */
enum GemCut {
    /** For gems without a look of their own. */
    OCTAGON(0.65F, -1, 1, -0.7F, 1, 0.7F, 0.65F, 1),
    /** Dead Man's Leap: a drop that points up. */
    DROP(0.18F, -1, 0.72F, -0.2F, 0.88F, 0.4F, 0.45F, 1),
    /** Patient Shell. */
    HEXAGON(0.55F, -0.92F, 1, -0.08F, 1, 0.08F, 0.55F, 0.92F),
    /** Old Grudge: a square on its corner. */
    DIAMOND(true, 0.12F, -1, 1, -0.12F, 1, 0.12F, 0.12F, 1),
    /** Coffin Sleep: broad shoulders and a narrow foot. */
    COFFIN(0.45F, -1, 0.85F, -0.4F, 0.68F, 0.35F, 0.48F, 1),
    /** Spider's Patience. */
    ROUND(0.41F, -1, 1, -0.41F, 1, 0.41F, 0.41F, 1),
    /** Swallowed Arrow. */
    TRIANGLE(0.15F, -1, 0.72F, -0.05F, 1, 0.65F, 0.8F, 0.92F),
    /** Gallows Thread: tall and narrow. */
    TALL(0.42F, -1, 0.7F, -0.74F, 0.7F, 0.74F, 0.42F, 1),
    /** Shared Vein: wider than high. */
    WIDE(0.55F, -0.66F, 1, -0.26F, 1, 0.26F, 0.55F, 0.66F);

    // The light comes from above, as on the game's own pictures.
    static final float[] BRIGHT = {1.3F, 1.1F, 0.8F, 0.55F, 0.5F, 0.6F, 0.95F, 1.45F};
    // Three pieces make a flat top with eight corners.
    static final int[][] TOP = {{7, 0, 1, 2}, {7, 2, 3, 6}, {6, 3, 4, 5}};

    private static final GemCut[] ALL = values();
    static final int COUNT = ALL.length;

    // The right half; the left mirrors it.
    private final float[] right;

    /** Whether what shows inside is an ember, which breathes. */
    final boolean ember;

    GemCut(float... right) {
        this(false, right);
    }

    GemCut(boolean ember, float... right) {
        this.ember = ember;
        this.right = right;
    }

    /** By the gem file's {@code model}. */
    static GemCut of(int look) {
        return ALL[look < COUNT ? look : 0];
    }

    float x(int corner) {
        int i = corner % 8;
        return i >= 1 && i <= 4 ? right[(i - 1) * 2] : -right[(i == 0 ? 0 : 8 - i) * 2];
    }

    float y(int corner) {
        int i = corner % 8;
        return i >= 1 && i <= 4 ? right[(i - 1) * 2 + 1] : right[(i == 0 ? 0 : 8 - i) * 2 + 1];
    }

    /** A corner on a stone of this size, moved outwards by a fixed length. */
    Vector3f corner(int corner, float wide, float high, float part, float out, float z) {
        Vector3f at = new Vector3f(x(corner) * wide * part, y(corner) * high * part, 0);
        float length = at.length();
        return at.mul((length + out) / length).add(0, 0, z);
    }
}
