package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.List;

/**
 * The inside of one room while it is furnished: what has to stay free and what is taken. Positions
 * count from the room's lowest corner.
 *
 * <p>Whatever stands on the floor counts as in the way, and the free floor must stay in as many
 * pieces as it was. So every door, chest and end of stairs that could be reached still can be, and
 * no nook is shut off.
 */
final class RoomSpace {
    final Box box;
    final int width;
    final int length;
    final int height;

    /** Columns that stay free: the fronts of doors and chests, and all around stairs. */
    private final boolean[][] kept;

    /** Columns where stairs stand or the floor is open. */
    private final boolean[][] stairs;

    private final boolean[][] solid;
    private final boolean[][][] taken;

    /** The cells in front of the doors and ends of stairs. */
    final List<int[]> ways = new ArrayList<>();

    /**
     * @param clear how many blocks inside each door stay free
     */
    RoomSpace(
            Room room, List<Door> doors, List<Stairs> flights, List<Opening> openings, int clear) {
        box = room.box();
        width = box.width();
        length = box.length();
        height = box.height();
        kept = new boolean[width][length];
        stairs = new boolean[width][length];
        solid = new boolean[width][length];
        taken = new boolean[width][height][length];
        for (Door door : doors) {
            front(door.box(), clear);
            door.passage().forEach(way -> front(way, clear));
        }
        openings.stream()
                .filter(o -> !o.kind().equals("window") && !o.kind().equals(Opening.WAY_OUT))
                .forEach(o -> front(o.box(), clear));
        openings.stream().filter(o -> o.kind().equals(Opening.WAY_OUT)).forEach(this::wayOut);
        flights.forEach(this::flight);
    }

    /** The ladder up to the land: nothing in its column up to the ceiling, and a way to it. */
    private void wayOut(Opening out) {
        Pos at = out.box().from();
        int x = at.x() - box.from().x();
        int z = at.z() - box.from().z();
        int y = at.y() - box.from().y();
        if (inside(x, z) && y >= 0 && y < height) {
            stairs[x][z] = true;
            way(x + dx(out.facing()), z + dz(out.facing()));
        }
    }

    /** Keeps the cells of the room that touch a doorway or a corridor. */
    private void front(Box way, int clear) {
        Pos from = box.from();
        Pos at = way.from();
        if (at.y() >= from.y() + height || at.y() + way.height() <= from.y()) {
            return;
        }
        for (int x = at.x() - from.x(); x < at.x() - from.x() + way.width(); x++) {
            for (int z = at.z() - from.z(); z < at.z() - from.z() + way.length(); z++) {
                way(x, z);
                // Those that are outside the room keep nothing.
                for (int deep = 1; deep <= clear; deep++) {
                    way(x - deep, z);
                    way(x + deep, z);
                    way(x, z - deep);
                    way(x, z + deep);
                }
            }
        }
    }

    private void way(int x, int z) {
        if (inside(x, z) && !kept[x][z]) {
            kept[x][z] = true;
            ways.add(new int[] {x, z});
        }
    }

    private void flight(Stairs flight) {
        Box way = flight.box();
        Pos from = box.from();
        Pos at = way.from();
        if (at.y() > from.y() + height || at.y() + way.height() < from.y()) {
            return;
        }
        int x = at.x() - from.x();
        int z = at.z() - from.z();
        // A spiral has its half steps beside it, and a ladder is entered from whichever side there
        // is floor: in a corner its front may be outside the room. Straight stairs have two ends.
        int around = flight.kind().equals(Stairs.STRAIGHT) ? 0 : 1;
        boolean here = false;
        for (int i = x; i < x + way.width(); i++) {
            for (int j = z; j < z + way.length(); j++) {
                if (inside(i, j)) {
                    stairs[i][j] = true;
                    here = true;
                }
            }
        }
        if (!here) {
            return;
        }
        for (int i = x - around; i < x + way.width() + around; i++) {
            for (int j = z - around; j < z + way.length() + around; j++) {
                if (inside(i, j) && !stairs[i][j]) {
                    way(i, j);
                }
            }
        }
        Facing side = flight.facing();
        switch (flight.kind()) {
            case Stairs.LADDER -> {
                way(x + dx(side), z + dz(side));
                if (inside(x - dx(side), z - dz(side))) {
                    stairs[x - dx(side)][z - dz(side)] = true;
                }
            }
            case Stairs.STRAIGHT -> {
                // Before the first step and after the last, and one block beside the whole.
                for (int i = x - 1; i <= x + way.width(); i++) {
                    for (int j = z - 1; j <= z + way.length(); j++) {
                        boolean endX = dx(side) != 0 && (i < x || i >= x + way.width());
                        boolean endZ = dz(side) != 0 && (j < z || j >= z + way.length());
                        if ((endX && j >= z && j < z + way.length())
                                || (endZ && i >= x && i < x + way.width())) {
                            way(i, j);
                        }
                    }
                }
            }
            default -> {}
        }
    }

    static int dx(Facing side) {
        return side == Facing.EAST ? 1 : side == Facing.WEST ? -1 : 0;
    }

    static int dz(Facing side) {
        return side == Facing.SOUTH ? 1 : side == Facing.NORTH ? -1 : 0;
    }

    boolean inside(int x, int z) {
        return x >= 0 && x < width && z >= 0 && z < length;
    }

    /** Whether something stands or hangs at the spot, or may not. */
    boolean taken(int x, int y, int z) {
        return taken[x][y][z] || stairs[x][z];
    }

    boolean kept(int x, int z) {
        return kept[x][z];
    }

    /** Floor that nothing stands on. */
    boolean free(int x, int z) {
        return inside(x, z) && !solid[x][z] && !stairs[x][z];
    }

    /** Whether stairs stand there or the floor is open. */
    boolean stairs(int x, int z) {
        return stairs[x][z];
    }

    /** Leaves only so many blocks open over the floor there, or none. */
    void shut(int x, int z, int open) {
        solid[x][z] |= open == 0;
        for (int y = open; y < height; y++) {
            taken[x][y][z] = true;
        }
    }

    void take(int x, int y, int z) {
        taken[x][y][z] = true;
    }

    void stand(int x, int z) {
        solid[x][z] = true;
    }

    void keep(int x, int z) {
        way(x, z);
    }

    /** Whether standing something on these columns would cut a part of the floor off. */
    boolean cuts(List<int[]> columns) {
        int[][] before = parts();
        List<int[]> changed = new ArrayList<>();
        for (int[] column : columns) {
            if (!solid[column[0]][column[1]]) {
                solid[column[0]][column[1]] = true;
                changed.add(column);
            }
        }
        int[][] after = parts();
        changed.forEach(column -> solid[column[0]][column[1]] = false);
        int[] now = new int[width * length + 1];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < length; z++) {
                int part = before[x][z];
                if (part > 0 && after[x][z] > 0) {
                    if (now[part] == 0) {
                        now[part] = after[x][z];
                    } else if (now[part] != after[x][z]) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** For every free column the number of the part of the floor it belongs to, from 1. */
    private int[][] parts() {
        int[][] parts = new int[width][length];
        int[] open = new int[width * length];
        int count = 0;
        for (int start = 0; start < open.length; start++) {
            if (!free(start % width, start / width) || parts[start % width][start / width] != 0) {
                continue;
            }
            parts[start % width][start / width] = ++count;
            open[0] = start;
            for (int next = 0, end = 1; next < end; next++) {
                int x = open[next] % width;
                int z = open[next] / width;
                for (Facing side : Facing.values()) {
                    int i = x + dx(side);
                    int j = z + dz(side);
                    if (free(i, j) && parts[i][j] == 0) {
                        parts[i][j] = count;
                        open[end++] = j * width + i;
                    }
                }
            }
        }
        return parts;
    }
}
