package io.github.virtuouz.slop.bosses.client.beam;

import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import java.util.Arrays;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * The marked part of one block top, cut into what is drawn.
 *
 * @param quads corners of the marked surface, x and z by fours
 * @param edges the border of the marked ground: two points each, then which way is inward
 */
record GroundPiece(BeamFootprint.Cell cell, float[] quads, float[] edges) {
    long key() {
        return BlockPos.asLong(cell.x(), (int) Math.floor(cell.y() * 2), cell.z());
    }

    /** With a border also along the sides beside ground that is wholly sheltered. */
    GroundPiece beside(Set<Long> sheltered) {
        int[][] sides = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        Floats more = null;
        for (int[] side : sides) {
            boolean shelter = false;
            // Also a step up or down.
            for (int up = -1; up <= 1; up++) {
                shelter |=
                        sheltered.contains(
                                BeamFootprint.key(
                                        cell.x() + side[0], cell.y() + up, cell.z() + side[1]));
            }
            if (!shelter) {
                continue;
            }
            if (more == null) {
                more = new Floats();
                more.add(edges);
            }
            float at = side[0] + side[1] < 0 ? 0 : 1;
            float inward = at == 0 ? 1 : -1;
            if (side[0] != 0) {
                more.add(at, 0, at, 1, inward, 0);
            } else {
                more.add(0, at, 1, at, 0, inward);
            }
        }
        return more == null ? this : new GroundPiece(cell, quads, more.array());
    }

    static GroundPiece of(BeamFootprint.Cell cell) {
        int fine = BeamFootprint.FINE;
        Floats quads = new Floats();
        Floats edges = new Floats();
        boolean whole = cell.covered() == 0;
        for (float value : cell.field()) {
            whole &= value <= 0;
        }
        if (whole) {
            quads.add(0, 0, 0, 1, 1, 1, 1, 0);
        } else {
            for (int j = 0; j < fine; j++) {
                for (int i = 0; i < fine; i++) {
                    if (cell.struck(i, j)) {
                        square(cell, i, j, quads, edges);
                    }
                }
            }
        }
        return new GroundPiece(cell, quads.array(), edges.array());
    }

    /** Cuts one square of the grid along the beam's surface. */
    private static void square(BeamFootprint.Cell cell, int i, int j, Floats quads, Floats edges) {
        int fine = BeamFootprint.FINE;
        int row = fine + 1;
        float[] field = cell.field();
        float[] value = {
            field[j * row + i],
            field[(j + 1) * row + i],
            field[(j + 1) * row + i + 1],
            field[j * row + i + 1]
        };
        float low = (float) i / fine;
        float high = (float) (i + 1) / fine;
        float near = (float) j / fine;
        float far = (float) (j + 1) / fine;
        float[] x = {low, low, high, high};
        float[] z = {near, far, far, near};
        float[] px = new float[8];
        float[] pz = new float[8];
        boolean[] cut = new boolean[8];
        int n = 0;
        for (int k = 0; k < 4; k++) {
            int next = (k + 1) % 4;
            if (value[k] <= 0) {
                px[n] = x[k];
                pz[n] = z[k];
                cut[n] = false;
                n++;
            }
            if (value[k] <= 0 != value[next] <= 0) {
                float share = value[k] / (value[k] - value[next]);
                px[n] = x[k] + (x[next] - x[k]) * share;
                pz[n] = z[k] + (z[next] - z[k]) * share;
                cut[n] = true;
                n++;
            }
        }
        if (n < 3) {
            return;
        }
        float cx = 0;
        float cz = 0;
        for (int k = 0; k < n; k++) {
            cx += px[k] / n;
            cz += pz[k] / n;
        }
        for (int k = 1; k + 1 < n; k += 2) {
            int last = Math.min(k + 2, n - 1);
            quads.add(px[0], pz[0], px[k], pz[k], px[k + 1], pz[k + 1], px[last], pz[last]);
        }
        for (int k = 0; k < n; k++) {
            int next = (k + 1) % n;
            // The border: where the beam's surface cuts the square, or shelter begins beside it.
            boolean border = cut[k] && cut[next] && onCut(px, pz, k, next, x, z);
            border |= shelterBeside(cell, i, j, px[k], pz[k], px[next], pz[next]);
            if (border) {
                edge(edges, px[k], pz[k], px[next], pz[next], cx, cz);
            }
        }
    }

    /** Two cut points make a border unless they lie along the same side of the square. */
    private static boolean onCut(float[] px, float[] pz, int a, int b, float[] x, float[] z) {
        boolean alongX = px[a] == px[b] && (px[a] == x[0] || px[a] == x[2]);
        boolean alongZ = pz[a] == pz[b] && (pz[a] == z[0] || pz[a] == z[1]);
        return !alongX && !alongZ;
    }

    private static boolean shelterBeside(
            BeamFootprint.Cell cell, int i, int j, float ax, float az, float bx, float bz) {
        int fine = BeamFootprint.FINE;
        if (ax == bx) {
            int beside = ax * fine <= i ? i - 1 : i + 1;
            return (ax * fine == i || ax * fine == i + 1)
                    && beside >= 0
                    && beside < fine
                    && !cell.struck(beside, j);
        }
        if (az == bz) {
            int beside = az * fine <= j ? j - 1 : j + 1;
            return (az * fine == j || az * fine == j + 1)
                    && beside >= 0
                    && beside < fine
                    && !cell.struck(i, beside);
        }
        return false;
    }

    private static void edge(
            Floats edges, float ax, float az, float bx, float bz, float cx, float cz) {
        float nx = bz - az;
        float nz = ax - bx;
        float length = (float) Math.sqrt(nx * nx + nz * nz);
        if (length < 1e-4F) {
            return;
        }
        float sign = nx * (cx - ax) + nz * (cz - az) < 0 ? -1 : 1;
        edges.add(ax, az, bx, bz, nx / length * sign, nz / length * sign);
    }

    private static final class Floats {
        private float[] values = new float[16];
        private int size;

        void add(float... more) {
            if (size + more.length > values.length) {
                values = Arrays.copyOf(values, (size + more.length) * 2);
            }
            System.arraycopy(more, 0, values, size, more.length);
            size += more.length;
        }

        float[] array() {
            return Arrays.copyOf(values, size);
        }
    }
}
