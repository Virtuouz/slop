package io.github.virtuouz.slop.core.api.placed;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * "Did a player place this?"
 *
 * <p>A mark belongs to a position. It is set when a player, or a player's dispenser, places a
 * block, a fluid or a fire, and stays while something is there, whatever it turns into. It goes
 * when the position becomes air. Pistons, falling blocks and flowing fluids take it along.
 *
 * <p>Not recorded: what was placed before the mod was there, by commands or world edit tools, by
 * mobs, and what grows later from something a player planted.
 */
public final class PlacedBlocks {
    private static final Perf.Part PART = Perf.part(SlopCore.MOD_ID, "placed blocks");
    private static final ThreadLocal<int[]> PLACING = ThreadLocal.withInitial(() -> new int[1]);

    private static AttachmentType<PlacedRecord> record;
    private static AttachmentType<Boolean> falling;

    private PlacedBlocks() {}

    public static void register() {
        record = AttachmentRegistry.createPersistent(id("placed_blocks"), PlacedRecord.CODEC);
        falling = AttachmentRegistry.createPersistent(id("placed_falling"), Codec.BOOL);
    }

    /** Not the mod's own name, so that the saved marks survive a move to another mod. */
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop", path);
    }

    /** False for a position in a chunk that isn't loaded. Nothing is loaded to find out. */
    public static boolean isPlaced(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && isPlaced(chunk, pos);
    }

    public static boolean isPlaced(LevelChunk chunk, BlockPos pos) {
        PlacedRecord found = chunk.getAttached(record);
        return found != null && found.get(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Sets or takes the mark, for features that move blocks around themselves. */
    public static void set(ServerLevel level, BlockPos pos, boolean placed) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) {
            set(chunk, pos, placed);
        }
    }

    public static void set(LevelChunk chunk, BlockPos pos, boolean placed) {
        PART.enter();
        try {
            setUnmeasured(chunk, pos, placed);
        } finally {
            PART.exit();
        }
    }

    private static void setUnmeasured(LevelChunk chunk, BlockPos pos, boolean placed) {
        PlacedRecord found = chunk.getAttached(record);
        if (found == null) {
            if (!placed) {
                return;
            }
            found = new PlacedRecord();
            chunk.setAttached(record, found);
        }
        if (found.set(pos.getX(), pos.getY(), pos.getZ(), placed)) {
            if (found.isEmpty()) {
                chunk.removeAttached(record);
            }
            chunk.setUnsaved(true);
        }
    }

    /** Every block that becomes another one while this runs is marked. */
    public static <T> T placing(Supplier<T> action) {
        int[] depth = PLACING.get();
        depth[0]++;
        try {
            return action.get();
        } finally {
            depth[0]--;
        }
    }

    public static boolean isPlacing() {
        return PLACING.get()[0] > 0;
    }

    /** Carries the mark of a block while it falls. */
    public static AttachmentType<Boolean> fallingMark() {
        return falling;
    }
}
