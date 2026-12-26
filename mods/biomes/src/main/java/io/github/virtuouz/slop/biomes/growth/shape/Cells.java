package io.github.virtuouz.slop.biomes.growth.shape;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

/** The blocks of one thing around its foot, which is at 0, 0, 0. */
public final class Cells {
    /** The direction that a log lies in. */
    public static final int X = 0;

    public static final int Y = 1;
    public static final int Z = 2;

    /** Together with a direction: bark on all sides, as the rings of a cut end would show. */
    public static final int BARK = 4;

    /** Leaves farther than this from wood fall. */
    public static final int LEAF_FAR = 6;

    private static final int[] SIDE_X = {0, 0, -1, 1, 0, 0};
    private static final int[] SIDE_Y = {-1, 1, 0, 0, 0, 0};
    private static final int[] SIDE_Z = {0, 0, 0, 0, -1, 1};

    private static final int LOWEST = -128;
    private static final int HIGHEST = 383;
    private static final int WIDEST = 63;
    private static final int NONE = -1;

    // Role, then four bits for the direction, one for a foot and the rest for a number.
    private static final int EXTRA = 4;
    private static final int FOOT = 1 << 8;
    private static final int NUMBER = 9;

    private final Int2IntOpenHashMap blocks = new Int2IntOpenHashMap();
    private final int reach;
    private final int above;

    /**
     * @param reach nothing is kept beyond it
     * @param above nor from this height on, where a ceiling is
     */
    public Cells(int reach, int above) {
        this.reach = Math.min(reach, WIDEST);
        this.above = Math.min(above, HIGHEST + 1);
        blocks.defaultReturnValue(NONE);
    }

    /** One block, as {@link #each} hands them out. */
    public interface Visitor {
        void block(int x, int y, int z, int cell);
    }

    static int at(int x, int y, int z) {
        return (y - LOWEST) << 14 | (z + 64) << 7 | x + 64;
    }

    static int x(int at) {
        return (at & 127) - 64;
    }

    static int y(int at) {
        return (at >> 14) + LOWEST;
    }

    static int z(int at) {
        return (at >> 7 & 127) - 64;
    }

    private boolean fits(int x, int y, int z) {
        return Math.abs(x) <= reach && Math.abs(z) <= reach && y >= LOWEST && y < above;
    }

    /** Puts a block there, whatever it was before. */
    void put(int x, int y, int z, Role role, int extra) {
        if (fits(x, y, z)) {
            blocks.put(at(x, y, z), role.ordinal() | extra << EXTRA);
        }
    }

    /** Puts a block where there is none yet, or only something softer. */
    void add(int x, int y, int z, Role role, int extra) {
        Role there = role(x, y, z);
        if (there == null || role.solid() && !there.solid() && there != Role.AIR) {
            put(x, y, z, role, extra);
        }
    }

    void number(int x, int y, int z, int number) {
        int at = at(x, y, z);
        int cell = blocks.get(at);
        if (cell != NONE) {
            blocks.put(at, cell & (1 << NUMBER) - 1 | number << NUMBER);
        }
    }

    /** From here it goes down to the ground, however deep that is. */
    void foot(int x, int y, int z) {
        int at = at(x, y, z);
        int cell = blocks.get(at);
        if (cell != NONE && fits(x, y, z)) {
            blocks.put(at, cell | FOOT);
        }
    }

    /** Leaves the land around a pool as it is near a place. The water stays. */
    public void keepLand(int x, int z, double within) {
        IntOpenHashSet columns = new IntOpenHashSet();
        each((dx, dy, dz, cell) -> {
            boolean bank = role(cell) == Role.TURF || role(cell) == Role.BANK;
            if (bank && Math.hypot(dx - x, dz - z) <= within) {
                columns.add(at(dx, 0, dz));
            }
        });
        blocks.keySet().removeIf((int at) -> columns.contains(at(x(at), 0, z(at))));
    }

    void remove(int x, int y, int z) {
        blocks.remove(at(x, y, z));
    }

    /** Null if there is nothing. */
    public Role role(int x, int y, int z) {
        if (!fits(x, y, z)) {
            return null;
        }
        int cell = blocks.get(at(x, y, z));
        return cell == NONE ? null : role(cell);
    }

    /** What {@link #each} would hand out, or a negative number. */
    int get(int x, int y, int z) {
        return blocks.get(at(x, y, z));
    }

    public static Role role(int cell) {
        return Role.of(cell & 15);
    }

    /** The direction of a log, or for a strand the side it holds on to. */
    public static int extra(int cell) {
        return cell >> EXTRA & 15;
    }

    /** The direction alone. */
    public static int axis(int cell) {
        return extra(cell) & 3;
    }

    public static boolean bark(int cell) {
        return (extra(cell) & BARK) != 0;
    }

    public static boolean foot(int cell) {
        return (cell & FOOT) != 0;
    }

    /** How far leaves are from wood, or which sign of a piece it is. */
    public static int number(int cell) {
        return cell >> NUMBER;
    }

    public int size() {
        return blocks.size();
    }

    public void each(Visitor visitor) {
        for (Int2IntMap.Entry entry : blocks.int2IntEntrySet()) {
            int at = entry.getIntKey();
            visitor.block(x(at), y(at), z(at), entry.getIntValue());
        }
    }

    /** In an order that doesn't depend on how they came in. */
    int[] sorted() {
        int[] all = blocks.keySet().toIntArray();
        java.util.Arrays.sort(all);
        return all;
    }

    /** Takes out what holds on to nothing, and tells leaves how far they are from wood. */
    void settle(Land land) {
        dropLoose(land);
        IntArrayFIFOQueue open = new IntArrayFIFOQueue();
        Int2IntOpenHashMap far = new Int2IntOpenHashMap();
        far.defaultReturnValue(NONE);
        boolean wood = false;
        for (int at : sorted()) {
            if (role(blocks.get(at)) == Role.WOOD || role(blocks.get(at)) == Role.ROOT) {
                wood = true;
                far.put(at, 0);
                open.enqueue(at);
            }
        }
        if (!wood) {
            return;
        }
        while (!open.isEmpty()) {
            int at = open.dequeueInt();
            for (int side = 0; side < SIDE_X.length; side++) {
                int next = beside(at, side);
                int cell = blocks.get(next);
                if (cell != NONE && role(cell) == Role.LEAF && far.get(next) == NONE) {
                    far.put(next, far.get(at) + 1);
                    open.enqueue(next);
                }
            }
        }
        IntArrayList loose = new IntArrayList();
        for (Int2IntMap.Entry entry : blocks.int2IntEntrySet()) {
            if (role(entry.getIntValue()) == Role.LEAF) {
                int distance = far.get(entry.getIntKey());
                // So far out they would not fall with the others.
                if (distance == NONE || distance > LEAF_FAR) {
                    loose.add(entry.getIntKey());
                } else {
                    entry.setValue(entry.getIntValue() & (1 << NUMBER) - 1 | distance << NUMBER);
                }
            }
        }
        loose.forEach(blocks::remove);
    }

    /** A furrow, a door or a gap may have cut off a block of wood or rock. */
    private void dropLoose(Land land) {
        IntOpenHashSet held = new IntOpenHashSet();
        IntArrayFIFOQueue open = new IntArrayFIFOQueue();
        for (Int2IntMap.Entry entry : blocks.int2IntEntrySet()) {
            int at = entry.getIntKey();
            if (!grown(entry.getIntValue())) {
                // Asking for the land can take long, and leaves are most of a tree.
                continue;
            }
            if (foot(entry.getIntValue()) || y(at) <= land.at(x(at), z(at)) + 1) {
                held.add(at);
                open.enqueue(at);
            }
        }
        while (!open.isEmpty()) {
            int at = open.dequeueInt();
            for (int side = 0; side < SIDE_X.length; side++) {
                int next = beside(at, side);
                int cell = blocks.get(next);
                if (cell != NONE && grown(cell) && held.add(next)) {
                    open.enqueue(next);
                }
            }
        }
        blocks.int2IntEntrySet()
                .removeIf(entry -> grown(entry.getIntValue()) && !held.contains(entry.getIntKey()));
    }

    private static boolean grown(int cell) {
        Role role = role(cell);
        return role == Role.WOOD || role == Role.ROOT || role == Role.ROCK;
    }

    static int beside(int at, int side) {
        return at(x(at) + SIDE_X[side], y(at) + SIDE_Y[side], z(at) + SIDE_Z[side]);
    }
}
