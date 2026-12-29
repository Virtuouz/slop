package io.github.virtuouz.slop.core.impl.fx;

/** Smooth chance that never repeats in any time a game runs: the same place gives the same. */
public final class Noise {
    private Noise() {}

    private static float hash(int x, int y, int z) {
        int h = x * 0x27d4eb2d ^ y * 0x165667b1 ^ z * 0x9e3779b1;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        h *= 0x297a2d39;
        h ^= h >>> 15;
        return (h & 0xffffff) / (float) 0x1000000;
    }

    private static float ease(float f) {
        return f * f * (3 - 2 * f);
    }

    /** 0 to 1. */
    public static float at(float x, float y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = ease(x - ix), fy = ease(y - iy);
        float a = hash(ix, iy, 0), b = hash(ix + 1, iy, 0);
        float c = hash(ix, iy + 1, 0), d = hash(ix + 1, iy + 1, 0);
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fy;
    }

    /** 0 to 1. */
    public static float at(float x, float y, float z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        float fx = ease(x - ix), fy = ease(y - iy), fz = ease(z - iz);
        float a = hash(ix, iy, iz), b = hash(ix + 1, iy, iz);
        float c = hash(ix, iy + 1, iz), d = hash(ix + 1, iy + 1, iz);
        float low = a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fy;
        a = hash(ix, iy, iz + 1);
        b = hash(ix + 1, iy, iz + 1);
        c = hash(ix, iy + 1, iz + 1);
        d = hash(ix + 1, iy + 1, iz + 1);
        float high = a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fy;
        return low + (high - low) * fz;
    }

    /** Coarse and fine together, 0 to 1. */
    public static float layered(float x, float y, float z, int layers) {
        float sum = 0, size = 0.5F, all = 0;
        for (int i = 0; i < layers; i++) {
            sum += size * at(x, y, z);
            all += size;
            x = x * 2.03F + 17.3F;
            y = y * 2.03F + 5.1F;
            z = z * 1.7F + 9.7F;
            size *= 0.5F;
        }
        return sum / all;
    }
}
