package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.growth.shape.Land;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * How high the ground will be where no chunk is made yet, by the dimension's noise, as the game's
 * structures ask for it. It knows nothing of ravines and of what other mods change. Feet go on down
 * to the real ground when they are written.
 */
final class HeightGuess implements Region.Guess {
    /** Asking takes long, so it is done for every fourth column in each direction. */
    private static final int STEP = 4;

    private static final int ROOM = 4;

    private static final int LOW = 0;
    private static final int HIGH = 192;

    private static final Heightmap.Types SOLID = Heightmap.Types.OCEAN_FLOOR_WG;

    /**
     * Heights that all things of a level share, as they often ask for the same places. Threads may
     * lose each other's entries, which only costs time.
     */
    static final class Memory {
        private record Top(long key, int floor) {}

        private final Top[] tops = new Top[1 << 14];

        private static int slot(long key) {
            return (int) (key * 0x9E3779B97F4A7C15L >>> 50);
        }
    }

    private final Memory memory;
    private final ChunkGenerator generator;
    private final LevelHeightAccessor heights;
    private final RandomState state;
    private final boolean ceiling;
    private final Long2IntOpenHashMap known = new Long2IntOpenHashMap();

    HeightGuess(
            Memory memory,
            ChunkGenerator generator,
            LevelHeightAccessor heights,
            RandomState state,
            boolean ceiling) {
        this.memory = memory;
        this.generator = generator;
        this.heights = heights;
        this.state = state;
        this.ceiling = ceiling;
    }

    @Override
    public int floor(int blockX, int y, int blockZ) {
        int x = Math.floorDiv(blockX, STEP) * STEP;
        int z = Math.floorDiv(blockZ, STEP) * STEP;
        double u = (double) (blockX - x) / STEP;
        double w = (double) (blockZ - z) / STEP;
        double sum = 0;
        for (int i = 0; i < 4; i++) {
            double part = ((i & 1) == 0 ? 1 - u : u) * ((i & 2) == 0 ? 1 - w : w);
            if (part > 0) {
                int corner = corner(x + (i & 1) * STEP, y, z + (i >> 1) * STEP);
                if (corner == Land.NONE) {
                    return Land.NONE;
                }
                sum += part * corner;
            }
        }
        return (int) Math.round(sum);
    }

    private int corner(int x, int y, int z) {
        long key = ChunkPos.asLong(x, z);
        if (known.containsKey(key)) {
            return known.get(key);
        }
        int floor = ceiling ? floorBelow(x, y, z) : top(x, z);
        known.put(key, floor);
        return floor;
    }

    private int top(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        int slot = Memory.slot(key);
        Memory.Top before = memory.tops[slot];
        if (before != null && before.key == key) {
            return before.floor;
        }
        int free = free(x, z);
        int floor = free <= heights.getMinBuildHeight() ? Land.NONE : free - 1;
        memory.tops[slot] = new Memory.Top(key, floor);
        return floor;
    }

    /** First looks where the ground nearly always is, as every block of height takes time. */
    private int free(int x, int z) {
        if (heights.getMinBuildHeight() <= LOW && heights.getMaxBuildHeight() >= HIGH) {
            int free =
                    generator.getBaseHeight(
                            x, z, SOLID, LevelHeightAccessor.create(LOW, HIGH - LOW), state);
            if (free > LOW && free < HIGH) {
                return free;
            }
        }
        return generator.getBaseHeight(x, z, SOLID, heights, state);
    }

    /** The floor nearest to a height that has some room above it. */
    private int floorBelow(int x, int y, int z) {
        NoiseColumn column = generator.getBaseColumn(x, z, heights, state);
        int best = Land.NONE;
        int free = 0;
        for (int at = heights.getMaxBuildHeight() - 1; at >= heights.getMinBuildHeight(); at--) {
            if (!BareLand.solid(column.getBlock(at))) {
                free++;
                continue;
            }
            if (free >= ROOM
                    && (best == Land.NONE || Math.abs(at + 1 - y) < Math.abs(best + 1 - y))) {
                best = at;
            }
            free = 0;
        }
        return best;
    }
}
