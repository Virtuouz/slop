package io.github.virtuouz.slop.biomes.growth.shape;

/** Draws trunks, branches and everything else that is long and has a thickness. */
final class Limbs {
    /** Below this a limb is a single row of blocks. */
    private static final double THIN = 0.8;

    /** A point, in blocks. The middle of a block is a whole number. */
    record Point(double x, double y, double z) {
        Point plus(double dx, double dy, double dz) {
            return new Point(x + dx, y + dy, z + dz);
        }

        static Point between(Point a, Point b, double t) {
            return new Point(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t);
        }

        double far(Point other) {
            return Math.sqrt(
                    (x - other.x) * (x - other.x)
                            + (y - other.y) * (y - other.y)
                            + (z - other.z) * (z - other.z));
        }
    }

    private Limbs() {}

    /**
     * @param from its thickness at the beginning, as a radius
     * @param to at the end
     */
    static void draw(Cells cells, Point a, Point b, double from, double to, Role role) {
        // Where a branch turns, every block would show its rings.
        int axis = along(a, b) | (role == Role.ROCK ? 0 : Cells.BARK);
        if (Math.max(from, to) < THIN) {
            row(cells, a, b, role, axis);
        } else {
            thick(cells, a, b, from, to, role, axis);
        }
    }

    /** One row of logs whose ends are cut or broken off. */
    static void log(Cells cells, Point a, Point b) {
        row(cells, a, b, Role.WOOD, along(a, b));
    }

    private static int along(Point a, Point b) {
        double x = Math.abs(b.x - a.x);
        double y = Math.abs(b.y - a.y);
        double z = Math.abs(b.z - a.z);
        return y >= x && y >= z ? Cells.Y : x >= z ? Cells.X : Cells.Z;
    }

    /** Every block touches the next one with a whole side. */
    private static void row(Cells cells, Point a, Point b, Role role, int axis) {
        int x = (int) Math.round(a.x);
        int y = (int) Math.round(a.y);
        int z = (int) Math.round(a.z);
        int dx = (int) Math.round(b.x) - x;
        int dy = (int) Math.round(b.y) - y;
        int dz = (int) Math.round(b.z) - z;
        int nx = Math.abs(dx);
        int ny = Math.abs(dy);
        int nz = Math.abs(dz);
        cells.add(x, y, z, role, axis);
        int ix = 0;
        int iy = 0;
        int iz = 0;
        while (ix < nx || iy < ny || iz < nz) {
            double tx = ix < nx ? (ix + 0.5) / nx : 2;
            double ty = iy < ny ? (iy + 0.5) / ny : 2;
            double tz = iz < nz ? (iz + 0.5) / nz : 2;
            if (ty <= tx && ty <= tz) {
                y += Integer.signum(dy);
                iy++;
            } else if (tx <= tz) {
                x += Integer.signum(dx);
                ix++;
            } else {
                z += Integer.signum(dz);
                iz++;
            }
            cells.add(x, y, z, role, axis);
        }
    }

    private static void thick(
            Cells cells, Point a, Point b, double from, double to, Role role, int axis) {
        double most = Math.max(from, to);
        double lx = b.x - a.x;
        double ly = b.y - a.y;
        double lz = b.z - a.z;
        double length = Math.max(1e-6, lx * lx + ly * ly + lz * lz);
        for (int y = low(a.y, b.y, most); y <= high(a.y, b.y, most); y++) {
            for (int z = low(a.z, b.z, most); z <= high(a.z, b.z, most); z++) {
                for (int x = low(a.x, b.x, most); x <= high(a.x, b.x, most); x++) {
                    double t =
                            Math.clamp(
                                    ((x - a.x) * lx + (y - a.y) * ly + (z - a.z) * lz) / length,
                                    0,
                                    1);
                    double ex = x - a.x - lx * t;
                    double ey = y - a.y - ly * t;
                    double ez = z - a.z - lz * t;
                    double r = Math.max(0.55, from + (to - from) * t);
                    if (ex * ex + ey * ey + ez * ez <= r * r) {
                        cells.add(x, y, z, role, axis);
                    }
                }
            }
        }
        row(cells, a, b, role, axis);
    }

    static int low(double a, double b, double r) {
        return (int) Math.ceil(Math.min(a, b) - r);
    }

    static int high(double a, double b, double r) {
        return (int) Math.floor(Math.max(a, b) + r);
    }
}
