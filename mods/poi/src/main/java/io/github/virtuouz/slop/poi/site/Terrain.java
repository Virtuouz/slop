package io.github.virtuouz.slop.poi.site;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The shape of the land as the chunk generator foretells it, without loading or making any chunk.
 * Caves that are carved later, features and other structures aren't in it. Every column is asked
 * for once, and one search can only ask for so many, because each is expensive. Not thread safe.
 */
public final class Terrain {
    public enum Cell {
        AIR,
        SOLID,
        WATER,
        /** Lava, or a fluid of another mod. */
        LAVA
    }

    /** One column of blocks. */
    public final class Column {
        private final NoiseColumn blocks;
        private int top = Integer.MIN_VALUE;
        private int ground = Integer.MIN_VALUE;

        private Column(NoiseColumn blocks) {
            this.blocks = blocks;
        }

        /** Air below and above the world. */
        public Cell at(int y) {
            if (y < minY || y >= maxY) {
                return Cell.AIR;
            }
            BlockState state = blocks.getBlock(y);
            if (state.isAir()) {
                return Cell.AIR;
            }
            if (!(state.getBlock() instanceof LiquidBlock)) {
                return Cell.SOLID;
            }
            return state.getFluidState().is(FluidTags.WATER) ? Cell.WATER : Cell.LAVA;
        }

        /** The first y above everything that isn't air; {@link #minY} in the void. */
        public int top() {
            if (top == Integer.MIN_VALUE) {
                top = maxY;
                while (top > minY && at(top - 1) == Cell.AIR) {
                    top--;
                }
            }
            return top;
        }

        /** The first y above the highest solid block; {@link #minY} without one. */
        public int ground() {
            if (ground == Integer.MIN_VALUE) {
                ground = top();
                while (ground > minY && at(ground - 1) != Cell.SOLID) {
                    ground--;
                }
            }
            return ground;
        }
    }

    /** Thrown when a search asks for more columns than it may. */
    static final class OutOfColumns extends RuntimeException {
        private static final long serialVersionUID = 1L;

        OutOfColumns() {
            super(null, null, false, false);
        }
    }

    private final ChunkGenerator generator;
    private final LevelHeightAccessor heights;
    private final RandomState random;
    private final int limit;
    private final int minY;
    private final int maxY;
    private final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();

    Terrain(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, int limit) {
        this.generator = generator;
        this.heights = heights;
        this.random = random;
        this.limit = limit;
        this.minY = heights.getMinBuildHeight();
        this.maxY = heights.getMaxBuildHeight();
    }

    /** The lowest y of the world. */
    public int minY() {
        return minY;
    }

    /** The first y above the world. */
    public int maxY() {
        return maxY;
    }

    public int seaLevel() {
        return generator.getSeaLevel();
    }

    /** How many columns have been asked for. */
    public int asked() {
        return columns.size();
    }

    public Column column(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        Column column = columns.get(key);
        if (column == null) {
            if (columns.size() >= limit) {
                throw new OutOfColumns();
            }
            column = new Column(generator.getBaseColumn(x, z, heights, random));
            columns.put(key, column);
        }
        return column;
    }
}
