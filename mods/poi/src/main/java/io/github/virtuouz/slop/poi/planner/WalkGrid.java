package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import java.util.Arrays;

/**
 * The blocks of a plan as far as walking goes, and how a player gets from one spot to the next.
 * Everything is solid until it is opened. A spot is the block the feet are in.
 *
 * <p>A player is two blocks high, walks to the four sides, jumps up one block if there is room
 * above the head, walks up steps without jumping, climbs ladders, water and spiral stairs, and
 * falls. Jumps across gaps are not counted on.
 */
final class WalkGrid {
    static final byte SOLID = 0;
    static final byte AIR = 1;
    static final byte WATER = 2;
    static final byte LADDER = 3;

    /** The open space of a spiral stair, which is climbed like a ladder. */
    static final byte SPIRAL = 4;

    /** The step of a stair: solid, but walked onto without a jump. */
    static final byte STEP = 5;

    /** Higher than a jump, like a fence. */
    static final byte TALL = 6;

    /** Never walked through or stood on. */
    static final byte LAVA = 7;

    /** The highest fall that doesn't hurt. */
    static final int SAFE_DROP = 3;

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** What a spot leads to. */
    interface Moves {
        /**
         * @param hurts whether the way there is a fall that hurts
         */
        void to(int spot, boolean hurts);
    }

    private final Pos low;
    private final int width;
    private final int height;
    private final int length;
    private final byte[] cells;
    private final boolean[] closed;

    /** A grid from one corner to the other, both inside it. */
    WalkGrid(Pos low, Pos high) {
        this.low = low;
        width = high.x() - low.x() + 1;
        height = high.y() - low.y() + 1;
        length = high.z() - low.z() + 1;
        cells = new byte[width * height * length];
        closed = new boolean[cells.length];
    }

    int size() {
        return cells.length;
    }

    /** -1 outside of the grid. */
    int spot(int x, int y, int z) {
        int i = x - low.x();
        int j = y - low.y();
        int k = z - low.z();
        if (i < 0 || j < 0 || k < 0 || i >= width || j >= height || k >= length) {
            return -1;
        }
        return (j * length + k) * width + i;
    }

    Pos pos(int spot) {
        return new Pos(
                spot % width + low.x(),
                spot / (width * length) + low.y(),
                spot / width % length + low.z());
    }

    void set(int x, int y, int z, byte cell) {
        int spot = spot(x, y, z);
        if (spot >= 0) {
            cells[spot] = cell;
        }
    }

    void fill(Box box, byte cell) {
        Pos from = box.from();
        for (int y = from.y(); y < from.y() + box.height(); y++) {
            for (int z = from.z(); z < from.z() + box.length(); z++) {
                for (int x = from.x(); x < from.x() + box.width(); x++) {
                    set(x, y, z, cell);
                }
            }
        }
    }

    /** Opens all locked blocks. */
    void unlock() {
        Arrays.fill(closed, false);
    }

    /** Makes a block solid until {@link #unlock}. */
    void lock(int spot) {
        closed[spot] = true;
    }

    byte at(int x, int y, int z) {
        int spot = spot(x, y, z);
        return spot < 0 || closed[spot] ? SOLID : cells[spot];
    }

    boolean passable(int x, int y, int z) {
        byte cell = at(x, y, z);
        return cell == AIR || climbable(cell);
    }

    private static boolean climbable(byte cell) {
        return cell == WATER || cell == LADDER || cell == SPIRAL;
    }

    /** Whether a player in this block doesn't fall. */
    private boolean held(int x, int y, int z) {
        byte below = at(x, y - 1, z);
        return below == SOLID
                || below == STEP
                || below == TALL
                || climbable(below)
                || climbable(at(x, y, z));
    }

    boolean fits(int x, int y, int z) {
        return passable(x, y, z) && passable(x, y + 1, z);
    }

    void moves(int from, Moves moves) {
        Pos pos = pos(from);
        int x = pos.x();
        int y = pos.y();
        int z = pos.z();
        // A jump starts from the ground, from water or from a spiral's slabs, not from a ladder.
        byte below = at(x, y - 1, z);
        boolean canJump =
                below == SOLID
                        || below == STEP
                        || below == TALL
                        || below == WATER
                        || below == SPIRAL
                        || at(x, y, z) == WATER;
        for (int[] side : SIDES) {
            int i = x + side[0];
            int k = z + side[1];
            if (fits(i, y, k)) {
                fall(i, y, k, moves);
            }
            byte ledge = at(i, y, k);
            if (canJump
                    && (ledge == SOLID || ledge == STEP)
                    && fits(i, y + 1, k)
                    && (ledge == STEP || passable(x, y + 2, z))) {
                add(i, y + 1, k, false, moves);
            }
        }
        if (climbable(at(x, y, z)) || climbable(at(x, y - 1, z))) {
            if (fits(x, y + 1, z) && held(x, y + 1, z)) {
                add(x, y + 1, z, false, moves);
            }
            if (passable(x, y - 1, z)) {
                fall(x, y - 1, z, moves);
            }
        }
    }

    /** Moves into a block and down from there to where the player stays. */
    private void fall(int x, int y, int z, Moves moves) {
        int down = y;
        while (!held(x, down, z) && passable(x, down - 1, z)) {
            down--;
        }
        if (held(x, down, z)) {
            add(x, down, z, y - down > SAFE_DROP && !climbable(at(x, down, z)), moves);
        }
    }

    private void add(int x, int y, int z, boolean hurts, Moves moves) {
        int spot = spot(x, y, z);
        if (spot >= 0) {
            moves.to(spot, hurts);
        }
    }
}
