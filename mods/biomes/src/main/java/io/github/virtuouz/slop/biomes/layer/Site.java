package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.data.Shape;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Where a landform is.
 *
 * @param scale how much narrower than in the file it is, where there is little room
 * @param turn direction of the longer side
 * @param level how high the land around it is
 */
public record Site(double x, double z, Shape shape, double scale, double turn, double level) {
    /** Between a landform and all other land. Its own rim wanders by up to half of this. */
    static final int MARGIN = 32;

    /** The rim is at least this high, or ponds would drain into a basin. */
    private static final double LOWEST = 65;

    private static final double[] SCALES = {1, 0.875, 0.75};
    private static final int LATTICE = 32;
    private static final int CANDIDATES = 8;
    private static final int TURNS = 8;

    /** What a place is searched in. */
    interface Land {
        boolean ours(double x, double z);

        double height(double x, double z);
    }

    public double reach() {
        return shape.radius() * scale * shape.stretch() + MARGIN / 2.0;
    }

    /** Distance from the middle in the blocks of the file, across. */
    double across(double atX, double atZ) {
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double along = ((atX - x) * cos + (atZ - z) * sin) / shape.stretch();
        return Math.hypot(along, (atZ - z) * cos - (atX - x) * sin) / scale;
    }

    /**
     * @param x middle of the area to search in
     * @param across about how large the area is
     * @return null if there is no room
     */
    static @Nullable Site search(
            Shape shape, Land land, double x, double z, double across, long seed) {
        int half = (int) Math.ceil(across * 0.75 / LATTICE);
        int side = 2 * half + 1;
        boolean[] ours = new boolean[side * side];
        for (int i = 0; i < ours.length; i++) {
            ours[i] = land.ours(x + (i / side - half) * LATTICE, z + (i % side - half) * LATTICE);
        }
        record Room(double blocks, double x, double z) {}
        List<Room> rooms = new ArrayList<>();
        double least = shape.radius() * SCALES[SCALES.length - 1] + MARGIN - LATTICE / 2.0;
        for (int i = 0; i < ours.length; i++) {
            double blocks = room(ours, side, i / side, i % side) * LATTICE;
            if (blocks >= least) {
                rooms.add(
                        new Room(
                                blocks,
                                x + (i / side - half) * LATTICE,
                                z + (i % side - half) * LATTICE));
            }
        }
        rooms.sort(Comparator.comparingDouble(Room::blocks).reversed());
        int turns = shape.stretch() == 1 ? 1 : TURNS;
        double first = Hash.fraction(Hash.of(seed, 5)) * Math.PI;
        for (double scale : SCALES) {
            double needed = shape.radius() * scale + MARGIN - LATTICE / 2.0;
            for (Room room : rooms.subList(0, Math.min(rooms.size(), CANDIDATES))) {
                for (int i = 0; i < turns && room.blocks >= needed; i++) {
                    double turn = first + i * Math.PI / turns;
                    Site site = new Site(room.x, room.z, shape, scale, turn, 0);
                    // The coarse look says no to most of them cheaply.
                    if (fits(site, land, 32) && fits(site, land, 8)) {
                        return new Site(room.x, room.z, shape, scale, turn, level(site, land));
                    }
                }
            }
        }
        return null;
    }

    /** From the outside in, where other land is likelier. */
    private static boolean fits(Site site, Land land, int step) {
        Shape shape = site.shape;
        double wide = shape.radius() * site.scale + MARGIN;
        double longer = shape.radius() * site.scale * shape.stretch() + MARGIN;
        for (double r = 1; r > 0; r -= step / wide) {
            int points = Math.max(1, (int) Math.ceil(2 * Math.PI * r * longer / step));
            for (int i = 0; i < points; i++) {
                double angle = i * 2 * Math.PI / points;
                double along = r * longer * Math.cos(angle);
                double aside = r * wide * Math.sin(angle);
                double x = site.x + along * Math.cos(site.turn) - aside * Math.sin(site.turn);
                double z = site.z + along * Math.sin(site.turn) + aside * Math.cos(site.turn);
                if (!land.ours(x, z) || step > 8 && r > 0.7 && land.height(x, z) < LOWEST) {
                    return false;
                }
            }
        }
        return true;
    }

    private static double level(Site site, Land land) {
        double sum = 0;
        double wide = site.shape.radius() * site.scale;
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            double along = wide * site.shape.stretch() * Math.cos(angle);
            double aside = wide * Math.sin(angle);
            sum +=
                    land.height(
                            site.x + along * Math.cos(site.turn) - aside * Math.sin(site.turn),
                            site.z + along * Math.sin(site.turn) + aside * Math.cos(site.turn));
        }
        return sum / 16;
    }

    /** Steps to the nearest point that isn't ours. */
    private static double room(boolean[] ours, int side, int i, int j) {
        if (!ours[i * side + j]) {
            return 0;
        }
        double nearest = Math.min(Math.min(i, j), Math.min(side - 1 - i, side - 1 - j)) + 1;
        int most = (int) nearest;
        for (int a = Math.max(0, i - most); a < Math.min(side, i + most); a++) {
            for (int b = Math.max(0, j - most); b < Math.min(side, j + most); b++) {
                if (!ours[a * side + b]) {
                    nearest = Math.min(nearest, Math.hypot(a - i, b - j));
                }
            }
        }
        return nearest;
    }
}
