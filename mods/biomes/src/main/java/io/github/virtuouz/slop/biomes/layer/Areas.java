package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.data.Location.Size;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.jetbrains.annotations.Nullable;

/**
 * Cuts a dimension into irregular areas of three sizes. Each point belongs to the nearest of many
 * scattered middles, found after the point was pushed about by noise, so that no border is
 * straight. Middling and large areas are made of whole small ones and so never cross them.
 */
final class Areas {
    static final int SIZES = Size.values().length;

    /** How far from its square's corner a middle may be, as a part of the square. */
    private static final double MARGIN = 0.12;

    private static final double WIDE = 1 / 170.0;
    private static final double WIDE_PUSH = 62;
    private static final double FINE = 1 / 45.0;
    private static final double FINE_PUSH = 14;

    /** How many are remembered in each direction, a power of two. */
    private static final int REMEMBERED = 64;

    private final long seed;
    private final double scale;
    private final ImprovedNoise pushX;
    private final ImprovedNoise pushZ;
    // Threads may overwrite each other's entries. All fields of an area are final, so whatever a
    // thread finds here is whole, and if it isn't the one it looks for it makes it again.
    private final Area[] remembered = new Area[REMEMBERED * REMEMBERED];

    /** A small area and the larger ones it is part of. Each array has one entry per size. */
    static final class Area {
        private final int squareX;
        private final int squareZ;
        final long[] ids;

        /** The middles, in blocks. */
        final double[] x;

        final double[] z;

        /** What the areas drew, see {@link Shares}. */
        final int[] numbers;

        /** Which rare biomes have it, once somebody asked. Safe without a lock, as above. */
        @Nullable Rares rares;

        private Area(int squareX, int squareZ, long[] ids, double[] x, double[] z, int[] numbers) {
            this.squareX = squareX;
            this.squareZ = squareZ;
            this.ids = ids;
            this.x = x;
            this.z = z;
            this.numbers = numbers;
        }

        double fromMiddle(int size) {
            return Math.sqrt(x[size] * x[size] + z[size] * z[size]);
        }
    }

    record Rares(int[] biomes) {
        static final Rares NONE = new Rares(new int[0]);
    }

    /**
     * @param scale how many times larger all areas are than usual
     */
    Areas(long seed, double scale) {
        this.seed = seed;
        this.scale = scale;
        pushX = new ImprovedNoise(new LegacyRandomSource(Hash.of(seed, 1)));
        pushZ = new ImprovedNoise(new LegacyRandomSource(Hash.of(seed, 2)));
    }

    double across(Size size) {
        return size.blocks * scale;
    }

    Area at(double blockX, double blockZ) {
        double x = blockX / scale;
        double z = blockZ / scale;
        double pushedX =
                x
                        + WIDE_PUSH * pushX.noise(x * WIDE, 0, z * WIDE)
                        + FINE_PUSH * pushX.noise(x * FINE, 99.5, z * FINE);
        double pushedZ =
                z
                        + WIDE_PUSH * pushZ.noise(x * WIDE, 0, z * WIDE)
                        + FINE_PUSH * pushZ.noise(x * FINE, 99.5, z * FINE);
        long square = nearest(0, pushedX, pushedZ);
        int squareX = (int) (square >> 32);
        int squareZ = (int) square;
        int slot = (squareX & REMEMBERED - 1) * REMEMBERED + (squareZ & REMEMBERED - 1);
        Area area = remembered[slot];
        if (area == null || area.squareX != squareX || area.squareZ != squareZ) {
            area = make(squareX, squareZ);
            remembered[slot] = area;
        }
        return area;
    }

    private Area make(int squareX, int squareZ) {
        long[] ids = new long[SIZES];
        double[] xs = new double[SIZES];
        double[] zs = new double[SIZES];
        int[] numbers = new int[SIZES];
        double x = middle(0, squareX, squareZ, 0);
        double z = middle(0, squareX, squareZ, 1);
        for (int size = 0; size < SIZES; size++) {
            long square = nearest(size, x, z);
            int inX = (int) (square >> 32);
            int inZ = (int) square;
            ids[size] = square;
            xs[size] = middle(size, inX, inZ, 0) * scale;
            zs[size] = middle(size, inX, inZ, 1) * scale;
            numbers[size] = (int) Hash.of(Hash.of(seed, size, 7), square) & Shares.NUMBERS - 1;
        }
        return new Area(squareX, squareZ, ids, xs, zs, numbers);
    }

    /** The square of the nearest middle, x in the upper half. */
    private long nearest(int size, double x, double z) {
        int across = Size.values()[size].blocks;
        int nearX = (int) Math.floor(x / across);
        int nearZ = (int) Math.floor(z / across);
        double best = Double.MAX_VALUE;
        long found = 0;
        for (int squareX = nearX - 1; squareX <= nearX + 1; squareX++) {
            for (int squareZ = nearZ - 1; squareZ <= nearZ + 1; squareZ++) {
                double awayX = middle(size, squareX, squareZ, 0) - x;
                double awayZ = middle(size, squareX, squareZ, 1) - z;
                double away = awayX * awayX + awayZ * awayZ;
                if (away < best) {
                    best = away;
                    found = (long) squareX << 32 | squareZ & 0xFFFFFFFFL;
                }
            }
        }
        return found;
    }

    private double middle(int size, int squareX, int squareZ, int axis) {
        double at = Hash.fraction(Hash.of(Hash.of(seed, size, axis), squareX, squareZ));
        int square = axis == 0 ? squareX : squareZ;
        return (square + MARGIN + (1 - 2 * MARGIN) * at) * Size.values()[size].blocks;
    }
}
