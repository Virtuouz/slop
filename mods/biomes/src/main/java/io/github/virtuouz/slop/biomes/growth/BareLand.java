package io.github.virtuouz.slop.biomes.growth;

import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * The land of a chunk before anything grew on it. What grows is chosen by this and not by the
 * blocks, which a neighboring chunk may have changed by then or not. So the order in which chunks
 * are made doesn't matter.
 *
 * <p>The game keeps nothing like it: it forgets its own heights when it saves a chunk that is half
 * made. So they are saved with it, until the chunk is complete.
 *
 * <p>It also remembers where the ground is no longer the land's own. Patches of plants leave such
 * places out, whether they came first or not. Otherwise a mushroom could push out some grass, and
 * then die of a root that the grass would have been spared.
 */
public final class BareLand {
    /** Implemented by the game's half made chunks. */
    public interface Carrier {
        @Nullable
        BareLand slopBiomes$bareLand();

        void slopBiomes$bareLand(@Nullable BareLand land);
    }

    /** What a chunk's file has for it. */
    public static final String TAG = "slop_biomes:bare_land";

    /** A room under a ceiling counts from this height on. */
    private static final int ROOM = 4;

    private static final int COLUMNS = 256;
    private static final byte VERSION = 1;

    // Where each column's rooms begin in the list, and one more for the end.
    private final short[] starts;
    // Three numbers for each: the topmost block of the ground, how many blocks of water or lava are
    // on it, and the first block above that isn't free.
    private final short[] rooms;

    // One bit for each: whether something of ours has changed the topmost block of the ground.
    private final byte[] touched;

    private BareLand(short[] starts, short[] rooms) {
        this(starts, rooms, new byte[bits(rooms)]);
    }

    private BareLand(short[] starts, short[] rooms, byte[] touched) {
        this.starts = starts;
        this.rooms = rooms;
        this.touched = touched;
    }

    private static int bits(short[] rooms) {
        return (rooms.length / 3 + 7) / 8;
    }

    /** As the game counts it for the height of the ground. */
    static boolean solid(BlockState state) {
        return Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state);
    }

    /** Null for a chunk without it. */
    public static @Nullable BareLand of(ChunkAccess chunk) {
        return chunk instanceof Carrier carrier ? carrier.slopBiomes$bareLand() : null;
    }

    /**
     * Remembers the land as it is now.
     *
     * @param ceiling whether the dimension has one, so that heights from above say nothing
     */
    public static BareLand note(ChunkAccess chunk, boolean ceiling) {
        if (ceiling) {
            return look(chunk, true);
        }
        short[] starts = new short[COLUMNS + 1];
        short[] rooms = new short[3 * COLUMNS];
        int count = 0;
        for (int column = 0; column < COLUMNS; column++) {
            int x = column & 15;
            int z = column >> 4;
            int floor = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            starts[column] = (short) count;
            if (floor >= chunk.getMinBuildHeight()) {
                rooms[3 * count] = (short) floor;
                rooms[3 * count + 1] = (short) Math.max(0, surface - floor);
                rooms[3 * count + 2] = (short) chunk.getMaxBuildHeight();
                count++;
            }
        }
        starts[COLUMNS] = (short) count;
        return new BareLand(starts, Arrays.copyOf(rooms, 3 * count));
    }

    /**
     * Works it out from the blocks: under a ceiling, and for chunks that came without it. Trees
     * that are there already don't count as land.
     */
    public static BareLand look(ChunkAccess chunk, boolean ceiling) {
        short[] starts = new short[COLUMNS + 1];
        short[] rooms = new short[3 * COLUMNS];
        int count = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bottom = chunk.getMinBuildHeight();
        int highest =
                Math.min(
                        chunk.getMaxBuildHeight(),
                        bottom + 16 * (chunk.getHighestFilledSectionIndex() + 1));
        for (int column = 0; column < COLUMNS; column++) {
            starts[column] = (short) count;
            int x = chunk.getPos().getMinBlockX() + (column & 15);
            int z = chunk.getPos().getMinBlockZ() + (column >> 4);
            int top = chunk.getMaxBuildHeight();
            int fluid = 0;
            for (int y = highest - 1; y >= bottom; y--) {
                BlockState state = chunk.getBlockState(pos.set(x, y, z));
                if (!state.getFluidState().isEmpty() && !solid(state)) {
                    fluid++;
                    continue;
                }
                if (!solid(state)
                        || state.is(BlockTags.LOGS)
                        || state.getBlock() instanceof LeavesBlock) {
                    fluid = 0;
                    continue;
                }
                // Above the ceiling of the Nether nothing grows.
                boolean outside = ceiling && top == chunk.getMaxBuildHeight();
                if (!outside && top - y > ROOM) {
                    if (3 * count + 3 > rooms.length) {
                        rooms = Arrays.copyOf(rooms, 2 * rooms.length);
                    }
                    rooms[3 * count] = (short) y;
                    rooms[3 * count + 1] = (short) fluid;
                    rooms[3 * count + 2] = (short) top;
                    count++;
                    if (!ceiling) {
                        break;
                    }
                }
                top = y;
                fluid = 0;
            }
        }
        starts[COLUMNS] = (short) count;
        return new BareLand(starts, Arrays.copyOf(rooms, 3 * count));
    }

    /** How many floors above each other a column has. The coordinates are those of the world. */
    int rooms(int x, int z) {
        int column = (z & 15) << 4 | x & 15;
        return starts[column + 1] - starts[column];
    }

    /** The room that a height is in, or else the nearest one. -1 if there is only empty space. */
    int room(int x, int y, int z) {
        int column = (z & 15) << 4 | x & 15;
        int best = -1;
        int nearest = Integer.MAX_VALUE;
        for (int room = starts[column]; room < starts[column + 1]; room++) {
            int away = Math.max(0, Math.max(floor(room) - y, y - rooms[3 * room + 2]));
            if (away < nearest) {
                nearest = away;
                best = room;
            }
        }
        return best;
    }

    /** The n-th room of a column from above. */
    int nth(int x, int z, int n) {
        return starts[(z & 15) << 4 | x & 15] + n;
    }

    int floor(int room) {
        return rooms[3 * room];
    }

    boolean touched(int room) {
        return (touched[room >> 3] & 1 << (room & 7)) != 0;
    }

    void touch(int room) {
        touched[room >> 3] |= (byte) (1 << (room & 7));
    }

    int fluid(int room) {
        return rooms[3 * room + 1];
    }

    int ceiling(int room) {
        return rooms[3 * room + 2];
    }

    public byte[] save() {
        ByteBuffer bytes = ByteBuffer.allocate(1 + COLUMNS + 2 * rooms.length + touched.length);
        bytes.put(VERSION);
        for (int column = 0; column < COLUMNS; column++) {
            bytes.put((byte) (starts[column + 1] - starts[column]));
        }
        // One kind of number after the other packs much better. Most are the same as the last.
        for (int kind = 0; kind < 3; kind++) {
            short last = 0;
            for (int i = kind; i < rooms.length; i += 3) {
                bytes.putShort((short) (rooms[i] - last));
                last = rooms[i];
            }
        }
        bytes.put(touched);
        return bytes.array();
    }

    /** Null if it isn't readable, for example from a later version. */
    public static @Nullable BareLand load(byte[] saved) {
        if (saved.length < 1 + COLUMNS || saved[0] != VERSION) {
            return null;
        }
        ByteBuffer bytes = ByteBuffer.wrap(saved, 1, saved.length - 1);
        short[] starts = new short[COLUMNS + 1];
        for (int column = 0; column < COLUMNS; column++) {
            int end = starts[column] + Byte.toUnsignedInt(bytes.get());
            if (end > Short.MAX_VALUE) {
                return null;
            }
            starts[column + 1] = (short) end;
        }
        short[] rooms = new short[3 * starts[COLUMNS]];
        if (bytes.remaining() != 2 * rooms.length + bits(rooms)) {
            return null;
        }
        for (int kind = 0; kind < 3; kind++) {
            short last = 0;
            for (int i = kind; i < rooms.length; i += 3) {
                last += bytes.getShort();
                rooms[i] = last;
            }
        }
        byte[] touched = new byte[bits(rooms)];
        bytes.get(touched);
        return new BareLand(starts, rooms, touched);
    }
}
