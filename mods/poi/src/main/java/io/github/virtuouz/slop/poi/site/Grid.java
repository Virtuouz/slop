package io.github.virtuouz.slop.poi.site;

import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntBinaryOperator;

/**
 * The columns of a footprint that the mod's kinds look at: a grid, about every 4 blocks, with what
 * lies between filled in from it. The land of the game's noise generators changes evenly over 4
 * blocks, so little is missed, though a narrow crack can be. Every column costs milliseconds in the
 * Overworld.
 */
final class Grid {
    record Point(int x, int z) {}

    private final SiteKind.Footprint area;
    private final int[] xs;
    private final int[] zs;

    Grid(SiteKind.Footprint area) {
        this.area = area;
        this.xs = line(area.width());
        this.zs = line(area.length());
    }

    /** From 0 to {@code size - 1}, both included. Wide footprints get wider steps. */
    private static int[] line(int size) {
        int steps = Math.max(1, Math.min(8, (size - 1 + 3) / 4));
        int[] line = new int[steps + 1];
        for (int i = 0; i <= steps; i++) {
            line[i] = Math.round((float) i * (size - 1) / steps);
        }
        return line;
    }

    /** The grid's columns in the world, the corners and the middle first to give up early. */
    List<Point> points() {
        List<Point> points = new ArrayList<>();
        for (int z : new int[] {0, area.length() - 1}) {
            for (int x : new int[] {0, area.width() - 1}) {
                points.add(at(x, z));
            }
        }
        points.add(at(xs[xs.length / 2], zs[zs.length / 2]));
        for (int z : zs) {
            for (int x : xs) {
                if (!points.contains(at(x, z))) {
                    points.add(at(x, z));
                }
            }
        }
        return points;
    }

    private Point at(int x, int z) {
        return new Point(area.x() + x, area.z() + z);
    }

    /** Three columns on one side, {@code margin} blocks outside the footprint, the middle first. */
    List<Point> outside(Facing side, int margin) {
        boolean acrossX = side == Facing.NORTH || side == Facing.SOUTH;
        int size = acrossX ? area.width() : area.length();
        int[] along = {size / 2, 0, size - 1};
        List<Point> points = new ArrayList<>();
        for (int a : along) {
            points.add(
                    switch (side) {
                        case NORTH -> at(a, -margin);
                        case SOUTH -> at(a, area.length() - 1 + margin);
                        case WEST -> at(-margin, a);
                        case EAST -> at(area.width() - 1 + margin, a);
                    });
        }
        return points;
    }

    /**
     * The side whose ground just outside is closest to the floor; a random one of equally good
     * ones.
     */
    Facing entrance(Terrain terrain, int margin, int floorY, Random random) {
        return entrance(terrain, margin, floorY, random, false);
    }

    /**
     * @param dry leaves out the sides where the land is under water, if any isn't
     */
    Facing entrance(Terrain terrain, int margin, int floorY, Random random, boolean dry) {
        List<Facing> best = new ArrayList<>();
        long bestCost = Long.MAX_VALUE;
        for (Facing side : Facing.values()) {
            // The middle of the side is where the door is likely to be.
            Point middle = outside(side, margin).get(0);
            int ground = terrain.column(middle.x(), middle.z()).ground();
            long cost = ground <= terrain.minY() ? Integer.MAX_VALUE : Math.abs(ground - floorY);
            if (dry && terrain.column(middle.x(), middle.z()).top() > ground) {
                cost += Integer.MAX_VALUE;
            }
            if (cost < bestCost) {
                best.clear();
                bestCost = cost;
            }
            if (cost == bestCost) {
                best.add(side);
            }
        }
        return best.get(random.nextInt(best.size()));
    }

    /**
     * Every column's height, filled in evenly between those of the grid, counted from {@code
     * floorY}. Empty if all of it is 0.
     */
    List<Integer> ground(IntBinaryOperator groundAt, int floorY) {
        List<Integer> ground = new ArrayList<>(area.width() * area.length());
        boolean flat = true;
        for (int z = 0; z < area.length(); z++) {
            int j = before(zs, z);
            double fz = (double) (z - zs[j]) / Math.max(1, zs[j + 1] - zs[j]);
            for (int x = 0; x < area.width(); x++) {
                int i = before(xs, x);
                double fx = (double) (x - xs[i]) / Math.max(1, xs[i + 1] - xs[i]);
                double near = mix(height(groundAt, i, j), height(groundAt, i + 1, j), fx);
                double far = mix(height(groundAt, i, j + 1), height(groundAt, i + 1, j + 1), fx);
                int here = (int) Math.round(mix(near, far, fz)) - floorY;
                flat &= here == 0;
                ground.add(here);
            }
        }
        return flat ? List.of() : ground;
    }

    private int height(IntBinaryOperator groundAt, int i, int j) {
        return groundAt.applyAsInt(area.x() + xs[i], area.z() + zs[j]);
    }

    private static int before(int[] line, int value) {
        int i = 0;
        while (i < line.length - 2 && line[i + 1] <= value) {
            i++;
        }
        return i;
    }

    private static double mix(double a, double b, double share) {
        return a + (b - a) * share;
    }
}
