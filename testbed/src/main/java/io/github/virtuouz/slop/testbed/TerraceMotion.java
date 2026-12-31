package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Stance;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Opening player pass from the terrace pilot, sampled in 30 fps frame units. */
final class TerraceMotion {
    private TerraceMotion() {}

    // Frame, right, forward, height, facing and stride amplitude.
    private static final float[][] ROUTE = {
        {0, 0, 0, 0, 0, 6},
        {18, -.6f, 3, 0, 3, 5},
        {21, -.6f, 3.4f, 0, 4, 5},
        {32, -.4f, 5, 1, 6, 6},
        {43, 0, 6.4f, 1, 9, 0},
        {53, 0, 6.4f, 1, 4, 0},
        {73, 0, 6.4f, 1, -3, 0},
        {76, 0, 6.4f, 1, -3, 0},
        {88, .2f, 2.8f, 0, -4, 1}
    };

    // Grip in model pixels (right, down, back), projected cut angle and depth,
    // chest turn, sink and support weight. Insert the far-side passage between guards.
    private static final float[][] SWORD = {
        {0, 7, 10, -3, 22, -.06f, 20, 2, 0},
        {12, 7, 10, -3, 30, -1.03f, 50, 2, 0},
        {20, 7, 10, -4, 15, -.32f, 19, 2, 0},
        {32, 7, 10, -4, 11, .4f, 32, 2, 0},
        {36, 6, 10, -5, -5, .25f, 47, 2, 0},
        {37, 3, 8, -1, 24, .35f, 94, 3, 1},
        {41, -.7f, 6, 4, 26, .36f, 130, 3, 1},
        {44, -4, 5, 6, 30, .38f, 138, 3, 1},
        {45, -6, 1, 6, 46, .25f, 121, 3, 1},
        {47, -6, 1, 5, 50, .25f, 105, 3, 1},
        {49, -7, 0, 4, 55, .2f, 73, 3, 1},
        {50, -6, 0, 2, 77, .15f, 57, 3, 1},
        {51, -5, 3, -7, 105, 0, 42, 3, 1},
        {53, -5, 3, -8, 170, -.6f, 28, 3, 1},
        {55, 0, 3, -10, 210, -2, 0, 3, 1},
        {56, 4, 4, -9, 315, -.8f, -22, 3, 1},
        {57, 7, 6, -7, 354, -.2f, -35, 4, 1},
        {58, 7, 9, -6, 384, .6f, -32, 4, 1},
        {59, 7, 9, -6, 388, .62f, -31, 4, 1},
        {64, 7, 9, -5, 378, .65f, -24, 3, 1},
        {69, 7, 9, -5, 390, .55f, -19, 3, 1},
        {74, 7, 8, -5, 409, .43f, -10, 3, 0},
        {78, 5, 2, -4, 284, -1, 10, 2, 0},
        {80, 6, 1, -4, 285, 0, 14, 2, 0},
    };

    static float[] sample(float f, float[][] keys) {
        int i = 1;
        while (i < keys.length - 1 && f > keys[i][0]) i++;
        float[] a = keys[i - 1], b = keys[i], out = a.clone();
        float t = Math.clamp((f - a[0]) / (b[0] - a[0]), 0, 1);
        for (int j = 1; j < a.length; j++) out[j] += t * (b[j] - a[j]);
        return out;
    }

    static float arc(float f, float start, float end) {
        float t = Math.clamp((f - start) / (end - start), 0, 1);
        return 4 * t * (1 - t);
    }

    private static float lift(float f) {
        return .48f * arc(f, 19, 33) + .43f * arc(f, 76, 88);
    }

    private static float rad(float angle) {
        return (float) Math.toRadians(angle);
    }

    static Vec3 root(float f) {
        float[] r = sample(f, ROUTE);
        return new Vec3(r[1], -60 + r[3] + lift(f), -r[2]);
    }

    private static Stance.Foot foot(float f, int side, float stride, float raised, float split) {
        return new Stance.Foot(
                new Vector3f(
                        side * (1.6f + split * 1.2f + 2.2f * arc(f, 9, 18)),
                        24 - raised,
                        side * (stride - split)),
                new Vector3f(side * .4f, 0, -1));
    }

    static boolean braced(float f) {
        return sample(f, SWORD)[8] > .5f;
    }

    static float facing(float f) {
        return sample(f, ROUTE)[4];
    }

    static Stance pose(float f) {
        float[] r = sample(f, ROUTE), k = sample(f, SWORD);

        float phase = f * .42f + .7f,
                stride = r[5] * (float) Math.sin(phase),
                step = r[5] * (float) Math.cos(phase);
        float tuck = lift(f) * 6, split = k[7] - 1;
        Vector3f grip = new Vector3f(-k[1], k[2], k[3]);
        Vector3f blade =
                new Vector3f(-(float) Math.cos(rad(k[4])), (float) Math.sin(rad(k[4])), k[5])
                        .normalize();
        Quaternionf weapon = Stance.turned(blade, new Vector3f(blade.y, -blade.x, 0));
        Vector3f free =
                new Vector3f(5 + .15f * tuck, 10 - tuck, -4 - stride * .6f)
                        .lerp(new Vector3f(grip).fma(-4, blade), k[8]);
        // Let go with the trailing hand as the pommel rolls above the crown.
        if (k[2] < 2) free.lerp(new Vector3f(1, 3, -6), Math.clamp((2 - k[2]) / 3, 0, 1));
        float recoil = arc(f, 59, 65) - .7f * arc(f, 65, 73);
        float lean = rad(5 + split * 4 + r[5] - tuck * 4);
        return new Stance(
                new Vector3f(0, 12 + k[7], 0),
                new Quaternionf().rotationY(rad(sample(f + 2, SWORD)[6] * .55f)),
                new Quaternionf()
                        .rotationYXZ(
                                rad(k[6]),
                                lean - .22f * recoil + .30f * arc(f, 34, 50),
                                .21f * recoil),
                new Quaternionf()
                        .rotationYXZ(
                                rad(k[6] * .79f),
                                lean * .45f - .30f * arc(f, 34, 50),
                                .28f * recoil),
                new Stance.Hand(grip, new Vector3f(-1, 1, 1), weapon),
                new Stance.Hand(free, new Vector3f(1, 1, 1), weapon),
                foot(f, -1, stride, tuck + Math.max(0, step), split),
                foot(f, 1, stride, tuck * .6f + Math.max(0, -step), split));
    }
}
