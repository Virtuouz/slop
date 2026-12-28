package io.github.virtuouz.slop.biomes.growth.shape;

import io.github.virtuouz.slop.biomes.data.Thing.Lobe;
import io.github.virtuouz.slop.biomes.data.Thing.Rock;
import io.github.virtuouz.slop.biomes.growth.shape.Limbs.Point;

/** Boulders, ridges, spikes, arches and fans, of whatever block. */
final class Rocks {
    private static final int FACETS = 9;

    private final Cells cells;
    private final Rock rock;
    private final Dice dice;
    private final Land land;
    private final Noise noise;

    private Rocks(Cells cells, Rock rock, Dice dice, Land land) {
        this.cells = cells;
        this.rock = rock;
        this.dice = dice;
        this.land = land;
        noise = new Noise(dice.seed());
    }

    static boolean raise(Cells cells, Rock rock, Dice dice, Land land) {
        Rocks rocks = new Rocks(cells, rock, dice, land);
        return switch (rock.shape()) {
            case RIDGE -> rocks.ridge();
            case BOULDER -> rocks.boulders();
            case SPIKE -> rocks.spikes();
            case ARCH -> rocks.arches();
            case FAN -> rocks.fan();
        };
    }

    private void put(int x, int y, int z, int axis) {
        if (y < land.above()) {
            cells.add(x, y, z, Role.ROCK, axis);
        }
    }

    /** The upper envelope of overlapping domes. Fill to the local floor on either flank. */
    private boolean ridge() {
        double length = dice.in(rock.size());
        double width = dice.in(rock.width()) / 2;
        double height = dice.in(rock.height());
        if (height > land.above()) {
            return false;
        }
        double angle = Math.toRadians(dice.in(rock.angle()));
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        // Bend all offsets together, sometimes leaving the line almost straight.
        double bend = dice.between(-1, 1);
        int far = rock.radius();
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                double along = (x * cos + z * sin) / length;
                if (Math.abs(along) > 1) {
                    continue;
                }
                double side = (z * cos - x * sin) / width;
                double high = 0;
                for (Lobe lobe : rock.lobes()) {
                    double u = (along - lobe.along()) / lobe.radius();
                    double v = (side - bend * lobe.side()) / lobe.width();
                    double square = 1 - u * u - v * v;
                    if (square > 0) {
                        double dome = Math.sqrt(square) * lobe.height();
                        // Soften the crease where two domes meet.
                        double overlap = high == 0 ? 0 : Math.max(0, 0.25 - Math.abs(dome - high));
                        high = Math.min(1, Math.max(high, dome) + overlap * overlap);
                    }
                }
                if (high == 0) {
                    continue;
                }
                int floor = land.at(x, z);
                // Refuse a cliff rather than putting a narrow pillar under the far end.
                if (Math.abs(floor + 1) > height) {
                    return false;
                }
                double rise = height * high;
                int top = (int) Math.round(rise);
                // Keep a solid crest for turf. Round the exposed flanks to half blocks.
                if (rock.slab().isPresent()
                        && rise < height * 0.95
                        && Math.abs(rise - top) > 0.25
                        && rise >= floor + 1) {
                    top = (int) Math.floor(rise);
                    cells.put(x, top, z, Role.SLAB, Cells.Y);
                }
                for (int y = floor + 1; y < top; y++) {
                    put(x, y, z, Cells.Y);
                }
            }
        }
        return true;
    }

    private boolean boulders() {
        double size = dice.in(rock.size());
        if (size > land.above()) {
            return false;
        }
        boulder(0, 0, size);
        // Often a piece of it lies beside it.
        if (size >= 2 && dice.chance(0.6)) {
            double turn = dice.turn();
            double small = size * dice.between(0.3, 0.5);
            double out = size * dice.between(0.8, 1.05);
            boulder(Math.cos(turn) * out, Math.sin(turn) * out, small);
        }
        return true;
    }

    /** A ball, longer to one side, from which flat pieces have been struck off. */
    private void boulder(double mx, double mz, double size) {
        double turn = dice.turn();
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double wide = size * dice.between(1, 1.2);
        double deep = size * dice.between(0.75, 0.95);
        double high = size * dice.between(0.7, 0.95);
        double[][] facets = new double[FACETS][];
        for (int i = 0; i < FACETS; i++) {
            double side = dice.turn();
            double up = dice.between(-0.3, 1);
            double flat = Math.sqrt(1 - up * up);
            facets[i] =
                    new double[] {
                        Math.cos(side) * flat, up, Math.sin(side) * flat, dice.between(0.62, 0.9)
                    };
        }
        int here = land.at((int) Math.round(mx), (int) Math.round(mz));
        if (here == Land.NONE) {
            return;
        }
        double middle = here + 0.5 + high * (1 - 2 * rock.sunk());
        int far = (int) Math.ceil(wide);
        for (int x = (int) mx - far; x <= mx + far; x++) {
            for (int z = (int) mz - far; z <= mz + far; z++) {
                int lowest = Integer.MAX_VALUE;
                for (int y = (int) (middle - high) - 1; y <= middle + high; y++) {
                    double u = ((x - mx) * cos + (z - mz) * sin) / wide;
                    double w = ((z - mz) * cos - (x - mx) * sin) / deep;
                    double v = (y - middle) / high;
                    double rough = (noise.at(x * 0.5, y * 0.5, z * 0.5) - 0.5) * 0.35 / size * 2;
                    if (u * u + v * v + w * w > 1 + rough || struck(facets, u, v, w, rough)) {
                        continue;
                    }
                    put(x, y, z, Cells.Y);
                    lowest = Math.min(lowest, y);
                }
                if (lowest != Integer.MAX_VALUE && lowest <= middle - high * 0.35) {
                    cells.foot(x, lowest, z);
                }
            }
        }
    }

    private static boolean struck(double[][] facets, double u, double v, double w, double rough) {
        for (double[] facet : facets) {
            if (u * facet[0] + v * facet[1] + w * facet[2] > facet[3] + rough) {
                return true;
            }
        }
        return false;
    }

    private boolean spikes() {
        int count = dice.whole(rock.count());
        double height = Math.min(dice.in(rock.height()), land.above() - 1);
        if (height < 3) {
            return false;
        }
        double size = dice.in(rock.size());
        double turn = dice.turn();
        spike(0, 0, size, height, turn, dice.between(0, 0.2));
        double first = dice.turn();
        for (int i = 1; i < count; i++) {
            double side = first + i * 2.4 + dice.between(-0.4, 0.4);
            double small = dice.between(0.35, 0.75);
            double out = size * dice.between(1.1, 1.9);
            // The small ones lean away from the large one.
            spike(
                    Math.cos(side) * out,
                    Math.sin(side) * out,
                    Math.max(1, size * small),
                    height * small * dice.between(0.7, 1),
                    side,
                    dice.between(0.05, 0.3));
        }
        return true;
    }

    private void spike(double mx, double mz, double size, double height, double side, double lean) {
        int here = land.at((int) Math.round(mx), (int) Math.round(mz));
        if (here == Land.NONE) {
            return;
        }
        double ridges = 3 + (int) (dice.next() * 3);
        double phase = dice.turn();
        for (int y = 0; y <= height; y++) {
            double t = y / height;
            double r = Math.max(0.5, size * Math.pow(1 - t, 0.85));
            double x = mx + Math.cos(side) * lean * y;
            double z = mz + Math.sin(side) * lean * y;
            for (int i = Limbs.low(x, x, r); i <= Limbs.high(x, x, r); i++) {
                for (int k = Limbs.low(z, z, r); k <= Limbs.high(z, z, r); k++) {
                    double around = Math.atan2(k - z, i - x);
                    double edge =
                            r * (0.86 + 0.14 * Math.sin(around * ridges + phase))
                                    + (noise.at(i * 0.4, y * 0.25, k * 0.4) - 0.5) * 0.5;
                    if (Math.hypot(i - x, k - z) <= Math.max(edge, 0.5)) {
                        put(i, here + 1 + y, k, Cells.Y);
                        if (y == 0) {
                            cells.foot(i, here + 1, k);
                        }
                    }
                }
            }
            Limbs.draw(
                    cells,
                    new Point(x, here + 1 + y, z),
                    new Point(x + Math.cos(side) * lean, here + 1 + y, z + Math.sin(side) * lean),
                    0.5,
                    0.5,
                    Role.ROCK);
        }
    }

    private boolean arches() {
        int count = dice.whole(rock.count());
        double size = dice.in(rock.size());
        double height = Math.min(dice.in(rock.height()), land.above() - 2.0);
        if (height < 3) {
            return false;
        }
        double apart = dice.in(rock.apart());
        double width = dice.in(rock.width()) / 2;
        double turn = dice.turn();
        double ax = -Math.sin(turn);
        double az = Math.cos(turn);
        boolean stands = false;
        for (int i = 0; i < count; i++) {
            double along = (i - (count - 1) / 2.0) * apart;
            // Ribs are the largest in the middle of the row.
            double part = count == 1 ? 1 : 1 - 0.45 * Math.pow(2.0 * i / (count - 1) - 1, 2);
            stands |=
                    arch(
                            ax * along,
                            az * along,
                            turn + dice.between(-0.06, 0.06),
                            size * part,
                            height * part * dice.between(0.9, 1),
                            width * (0.6 + 0.4 * part));
        }
        return stands;
    }

    private boolean arch(
            double mx, double mz, double turn, double half, double height, double width) {
        double dx = Math.cos(turn);
        double dz = Math.sin(turn);
        int left = land.at((int) Math.round(mx - dx * half), (int) Math.round(mz - dz * half));
        int right = land.at((int) Math.round(mx + dx * half), (int) Math.round(mz + dz * half));
        if (left == Land.NONE
                || right == Land.NONE
                || Math.abs(left - right) > height * 0.6
                || Math.max(left, right) + height >= land.above()) {
            return false;
        }
        double bow = dice.between(-0.12, 0.12) * height;
        double gap = rock.gap() * 0.5;
        double middle = 0.5 + dice.between(-0.06, 0.06);
        int steps = (int) Math.ceil((half + height) * 1.5);
        Point before = null;
        double thick = 0;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            if (Math.abs(t - middle) < gap) {
                before = null;
                continue;
            }
            double around = Math.PI * t;
            double up = Math.pow(Math.sin(around), 0.8);
            double sway = Math.sin(around) * bow;
            Point p =
                    new Point(
                            mx - dx * Math.cos(around) * half - dz * sway,
                            left + (right - left) * t + up * height,
                            mz - dz * Math.cos(around) * half + dx * sway);
            // Thick at the feet, and at a gap it ends in a point.
            double end = gap == 0 ? 0.55 : 0.25;
            double r = width * (end + (1 - end) * Math.pow(Math.abs(t - 0.5) * 2, 1.2));
            if (before != null) {
                Limbs.draw(cells, before, p, thick, r, Role.ROCK);
            }
            before = p;
            thick = r;
        }
        foot(mx - dx * half, left, mz - dz * half, width);
        foot(mx + dx * half, right, mz + dz * half, width);
        return true;
    }

    private void foot(double x, int here, double z, double width) {
        int far = (int) Math.ceil(width);
        int mx = (int) Math.round(x);
        int mz = (int) Math.round(z);
        for (int i = mx - far; i <= mx + far; i++) {
            for (int k = mz - far; k <= mz + far; k++) {
                for (int y = here - far; y <= here + 1; y++) {
                    if (cells.role(i, y, k) == Role.ROCK) {
                        cells.foot(i, y, k);
                        break;
                    }
                }
            }
        }
    }

    /** Branches in one plane, like a coral. */
    private boolean fan() {
        double height = Math.min(dice.in(rock.height()), land.above() - 1.0);
        double size = dice.in(rock.size());
        double width = dice.in(rock.width()) / 2;
        if (height < 3) {
            return false;
        }
        double turn = dice.turn();
        double dx = Math.cos(turn);
        double dz = Math.sin(turn);
        Point foot = new Point(0, 0, 0);
        Point neck = new Point(0, height * 0.18, 0);
        Limbs.draw(cells, foot, neck, width, Math.max(0.5, width * 0.8), Role.ROCK);
        int main = 3 + (int) (size / 3);
        for (int i = 0; i < main; i++) {
            double lean = (i / (main - 1.0) - 0.5) * 2.1 + dice.between(-0.1, 0.1);
            twig(neck, dx, dz, lean, height * 0.8, size, Math.max(0.5, width * 0.6), 5);
        }
        foot(0, -1, 0, width);
        return true;
    }

    private void twig(
            Point from,
            double dx,
            double dz,
            double lean,
            double height,
            double size,
            double thick,
            int left) {
        // Together the ends form a round rim.
        double length = Math.min(height, size * 1.6) * dice.between(0.24, 0.32);
        double across = from.x() * dx + from.z() * dz;
        double nx = Math.clamp(across + Math.sin(lean) * length, -size, size);
        double ny = from.y() + Math.cos(lean) * length;
        double rim = height * 1.22 * Math.sqrt(Math.max(0, 1 - nx * nx / (size * size * 1.05)));
        if (left == 0 || ny > rim) {
            return;
        }
        double wave = (noise.at(nx * 0.2, ny * 0.2, 0) - 0.5) * 1.4;
        Point to = new Point(nx * dx - dz * wave, ny, nx * dz + dx * wave);
        Limbs.draw(cells, from, to, thick, Math.max(0.5, thick * 0.7), Role.ROCK);
        double spread = dice.between(0.25, 0.45);
        double thin = Math.max(0.5, thick * 0.7);
        twig(to, dx, dz, lean * 0.8 - spread, height, size, thin, left - 1);
        twig(to, dx, dz, lean * 0.8 + spread, height, size, thin, left - 1);
    }
}
