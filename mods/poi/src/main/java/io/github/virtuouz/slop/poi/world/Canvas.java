package io.github.virtuouz.slop.poi.world;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a {@link Builder} draws on: one chunk's part of the world, in the plan's coordinates. Calls
 * outside of it do nothing. There is no way to read, so the chunks can be built in any order.
 */
public interface Canvas {
    /** What {@link #surface} says where the land isn't known. */
    int UNKNOWN = Integer.MIN_VALUE;

    /**
     * The first y over the land at a column that can be drawn on, trees not counted and water
     * counted, as it was before anything was built.
     */
    default int surface(int x, int z) {
        return UNKNOWN;
    }

    /** Whether the land there is under water or lava. */
    default boolean wet(int x, int z) {
        return false;
    }

    /** The first and last columns that can be drawn on. */
    int minX();

    int maxX();

    int minZ();

    int maxZ();

    /** Blocks that connect to their neighbors are connected later. */
    void set(int x, int y, int z, BlockState state);

    /**
     * Cuts away what stands here, such as a hillside or a tree. A canvas over a world leaves what
     * holds water or lava back.
     */
    default void clear(int x, int y, int z) {
        set(x, y, z, Blocks.AIR.defaultBlockState());
    }

    /** Makes room in the land. Unlike {@link #clear} it takes water and lava away too. */
    default void carve(int x, int y, int z) {
        set(x, y, z, Blocks.AIR.defaultBlockState());
    }

    /** Fills up the land: only where there is nothing, or only a plant, water or lava. */
    default void fill(int x, int y, int z, BlockState state) {
        set(x, y, z, state);
    }

    /** Closes the land: only where there is water or lava, or sand that would fall. */
    default void seal(int x, int y, int z, BlockState state) {}

    /** A chest that is filled from the loot table when it is first opened. */
    void chest(int x, int y, int z, Direction facing, String lootTable);

    /** A mob that stays until it is killed. */
    void mob(int x, int y, int z, Direction facing, String type);

    /**
     * Something else that holds items, such as a barrel, filled in the same way; or a vault, which
     * gives each player something for the place's key.
     *
     * @param key whether the key of the place is in it too
     */
    default void container(int x, int y, int z, BlockState state, String lootTable, boolean key) {
        set(x, y, z, state);
    }

    /** What somebody does here. */
    enum Duty {
        /** Walks about on this floor. */
        ROOM,
        /** Keeps watch on this spot and comes back to it. */
        POST,
        /** Is held, and so left alone by the others. */
        CAPTIVE
    }

    /**
     * @param key whether it has the key of the place: a guard drops it, a captive sells it
     */
    default void person(
            int x, int y, int z, Direction facing, String type, Duty duty, boolean key) {
        mob(x, y, z, facing, type);
    }

    /** The key of the place in a frame, looking this way from the wall. */
    default void frame(int x, int y, int z, Direction facing) {}

    /** The door or hatch here opens to the key of the place. */
    default void lock(int x, int y, int z) {}

    /** A painting that covers this block and the one above it. */
    default void painting(int x, int y, int z, Direction facing, String variant) {}
}
