package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;

/** The bare land of a chunk and those around it. While land is made, one to each side is all. */
final class Region {
    private final LevelAccessor level;
    private final int x;
    private final int z;
    private final boolean ceiling;
    private final int around;
    private final BareLand[] lands;

    /**
     * @param x of the chunk in the middle
     * @param around how many chunks to each side may be asked for
     */
    Region(LevelAccessor level, int x, int z, int around) {
        this.level = level;
        this.x = x;
        this.z = z;
        this.around = around;
        lands = new BareLand[(2 * around + 1) * (2 * around + 1)];
        ceiling = level.dimensionType().hasCeiling();
    }

    boolean has(int chunkX, int chunkZ) {
        return Math.abs(chunkX - x) <= around && Math.abs(chunkZ - z) <= around;
    }

    /** Null outside of the region. */
    @Nullable
    BareLand at(int blockX, int blockZ) {
        int dx = (blockX >> 4) - x + around;
        int dz = (blockZ >> 4) - z + around;
        if (!has(blockX >> 4, blockZ >> 4)) {
            return null;
        }
        int i = dz * (2 * around + 1) + dx;
        if (lands[i] == null) {
            ChunkAccess chunk = level.getChunk(blockX >> 4, blockZ >> 4);
            BareLand noted = BareLand.of(chunk);
            lands[i] = noted != null ? noted : BareLand.look(chunk, ceiling);
        }
        return lands[i];
    }

    /** Says how high the ground is where nobody can look yet. */
    interface Guess {
        /** The topmost block of the ground near a height, or {@link Land#NONE}. */
        int floor(int blockX, int y, int blockZ);
    }

    /**
     * The land as a thing at this foot sees it.
     *
     * @param beyond asked outside of the foot's own chunk, for things that several chunks write.
     *     Each of these chunks sees other neighbors, and all must get the same answer.
     */
    Land around(BlockPos foot, @Nullable Guess beyond) {
        BareLand home = at(foot.getX(), foot.getZ());
        int room = home.room(foot.getX(), foot.getY(), foot.getZ());
        int above = room < 0 ? 0 : home.ceiling(room) - foot.getY();
        int chunkX = foot.getX() >> 4;
        int chunkZ = foot.getZ() >> 4;
        return new Land() {
            @Override
            public int at(int dx, int dz) {
                int blockX = foot.getX() + dx;
                int blockZ = foot.getZ() + dz;
                boolean own = blockX >> 4 == chunkX && blockZ >> 4 == chunkZ;
                int floor =
                        own || beyond == null
                                ? Region.this.floor(blockX, foot.getY(), blockZ)
                                : beyond.floor(blockX, foot.getY(), blockZ);
                return floor == NONE ? NONE : floor - foot.getY();
            }

            @Override
            public int above() {
                return above;
            }
        };
    }

    /** The topmost block of the ground near a height, or {@link Land#NONE}. */
    int floor(int blockX, int y, int blockZ) {
        BareLand land = at(blockX, blockZ);
        if (land == null) {
            return Land.NONE;
        }
        int room = land.room(blockX, y, blockZ);
        return room < 0 ? Land.NONE : land.floor(room);
    }

    /**
     * Tells that something of ours takes the place of a block.
     *
     * @return whether that was the topmost of the ground, and still the land's own
     */
    boolean touch(int blockX, int y, int blockZ) {
        BareLand land = at(blockX, blockZ);
        int room = land == null ? -1 : land.room(blockX, y, blockZ);
        if (room < 0 || land.floor(room) != y || land.touched(room)) {
            return false;
        }
        land.touch(room);
        return true;
    }

    /** Whether the ground below is no longer the land's own. */
    boolean touched(int blockX, int y, int blockZ) {
        BareLand land = at(blockX, blockZ);
        int room = land == null ? -1 : land.room(blockX, y, blockZ);
        return room >= 0 && land.touched(room);
    }

    /** A leaning tree must fit the same cavern all the way out to its last twig. */
    boolean fitsTree(BlockPos foot, Cells cells) {
        if (!ceiling) {
            return true;
        }
        boolean[] fits = {true};
        cells.each((dx, dy, dz, cell) -> {
            if (!fits[0]) {
                return;
            }
            int x = foot.getX() + dx;
            int y = foot.getY() + dy;
            int z = foot.getZ() + dz;
            BareLand land = at(x, z);
            int room = land == null ? -1 : land.room(x, foot.getY(), z);
            fits[0] =
                    room >= 0
                            && (!Cells.foot(cell) || land.fluid(room) == 0)
                            && y < land.ceiling(room)
                            && (y > land.floor(room) + land.fluid(room)
                                    || dy <= 0
                                            && land.fluid(room) == 0
                                            && y >= land.floor(room) - 1);
        });
        return fits[0];
    }

    /** Whether there was nothing there but air, water or lava. */
    boolean open(int blockX, int y, int blockZ) {
        BareLand land = at(blockX, blockZ);
        if (land == null) {
            return false;
        }
        int room = land.room(blockX, y, blockZ);
        return room < 0 || y > land.floor(room) && y < land.ceiling(room);
    }

    /** Whether there was water or lava. */
    boolean wet(int blockX, int y, int blockZ) {
        BareLand land = at(blockX, blockZ);
        int room = land == null ? -1 : land.room(blockX, y, blockZ);
        return room >= 0 && y > land.floor(room) && y <= land.floor(room) + land.fluid(room);
    }

    /** How deep the water or lava above the ground is. */
    int depth(int blockX, int y, int blockZ) {
        BareLand land = at(blockX, blockZ);
        int room = land == null ? -1 : land.room(blockX, y, blockZ);
        return room < 0 ? 0 : land.fluid(room);
    }
}
