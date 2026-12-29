package io.github.virtuouz.slop.bosses.giant;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Lets the picture reach farther than the game draws. The giant stands beyond the last chunk, and
 * at a short render distance beyond the depth the game's view ends at. So she is drawn in two
 * slices. The near one ends inside the game's view, and gets exactly the depth the ground has
 * there, so that hills and towers hide her, and she them. The far one gets what is left of the
 * depth behind it.
 *
 * @param split the distance between the two
 * @param depth of the split, from 0 to 1
 * @param a and b of the game's own view: the depth of a place at distance d is -a + b / d
 */
public record GiantLens(Matrix4f view, float a, float b, float split, float depth) {
    /** Farther than any part of her or of her disc. */
    public static final float FARTHEST = 2400;

    private static final float SHARE = 0.45F;
    private static final float LONGEST = 700;

    /** For the view the game draws with now, or null if it isn't the usual kind. */
    @Nullable
    public static GiantLens of(Matrix4f view) {
        // The view may also bob and tilt, which moves both rows alike: b only shows in the last
        // column, and a in all others.
        float[] z = {view.m02(), view.m12(), view.m22()};
        float[] w = {view.m03(), view.m13(), view.m23()};
        int i = 0;
        for (int k = 1; k < 3; k++) {
            if (Math.abs(w[k]) > Math.abs(w[i])) {
                i = k;
            }
        }
        if (Math.abs(w[i]) < 0.1F) {
            return null;
        }
        float a = -z[i] / w[i];
        float b = view.m32() + a * view.m33();
        float near = b / (a - 1);
        // One that never ends has a at -1.
        float far = a >= -1.0000001F ? Float.MAX_VALUE : b / (a + 1);
        if (!(a <= -0.99F && a > -1.1F && b < 0 && near > 0.001F && near < 4 && far > 16)) {
            return null;
        }
        float split = Math.min(far * SHARE, LONGEST);
        return new GiantLens(view, a, b, split, depth(a, b, split));
    }

    private static float depth(float a, float b, float distance) {
        return (-a + b / distance + 1) / 2;
    }

    /** The depth the game gives to a place at this distance. */
    public float depth(float distance) {
        return depth(a, b, distance);
    }

    /** The view of a slice. */
    public Matrix4f slice(boolean far) {
        float near = b / (a - 1);
        return far ? between(split, FARTHEST) : between(near, split);
    }

    private Matrix4f between(float from, float to) {
        float c = -(to + from) / (to - from);
        float d = -2 * to * from / (to - from);
        // The new depth from the old: z' = -c w + (z + a w) d / b.
        float s = d / b;
        float t = a * s - c;
        Matrix4f out = new Matrix4f(view);
        out.m02(view.m02() * s + view.m03() * t);
        out.m12(view.m12() * s + view.m13() * t);
        out.m22(view.m22() * s + view.m23() * t);
        out.m32(view.m32() * s + view.m33() * t);
        return out;
    }
}
