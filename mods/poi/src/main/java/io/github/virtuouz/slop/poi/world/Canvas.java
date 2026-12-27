package io.github.virtuouz.slop.poi.world;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a {@link Builder} draws on: one chunk's part of the world, in the plan's coordinates. Calls
 * outside of it do nothing. There is no way to read, so the chunks can be built in any order.
 */
public interface Canvas {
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
}
