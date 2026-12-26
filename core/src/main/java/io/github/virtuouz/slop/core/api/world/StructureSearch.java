package io.github.virtuouz.slop.core.api.world;

import io.github.virtuouz.slop.core.impl.world.StructureFinder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Finds the nearest structure without stopping the server, which the game's own search may do for
 * minutes. It runs as short jobs beside the server thread, and other jobs get their turn between
 * them.
 *
 * <pre>{@code
 * StructureSearch.near(level, player.blockPosition(), 2000)
 *         .only(structure -> structure.is(MY_TAG))
 *         .except(visited)
 *         .start(MOD_ID, player.getUUID(), Wanted.online(player), found -> tell(found), () -> {});
 * }</pre>
 *
 * <p>For a chunk that was saved it reads what is there, for any other it asks what the world
 * generator would do. It makes and loads no chunks.
 */
public final class StructureSearch {
    /**
     * @param chunk where the structure begins, which tells it from others of its kind
     * @param pos the middle of that chunk; the height says nothing
     */
    public record Place(ResourceKey<Structure> structure, ChunkPos chunk, BlockPos pos) {}

    private final ServerLevel level;
    private final BlockPos from;
    private final int blocks;
    private Predicate<Holder<Structure>> only = structure -> true;
    private LongSet except = new LongOpenHashSet();

    private StructureSearch(ServerLevel level, BlockPos from, int blocks) {
        this.level = level;
        this.from = from.immutable();
        this.blocks = blocks;
    }

    /** All structures at most this many blocks away, not counting the height. */
    public static StructureSearch near(ServerLevel level, BlockPos from, int blocks) {
        if (blocks < 1 || blocks > 10000) {
            throw new IllegalArgumentException("Can't search " + blocks + " blocks");
        }
        return new StructureSearch(level, from, blocks);
    }

    /** Only these. Asked on the server thread, once for each structure there is. */
    public StructureSearch only(Predicate<Holder<Structure>> only) {
        this.only = only;
        return this;
    }

    /** None that begins in one of these chunks, as {@link ChunkPos#toLong} has them. */
    public StructureSearch except(LongSet chunks) {
        this.except = new LongOpenHashSet(chunks);
        return this;
    }

    /**
     * Call on the server thread.
     *
     * @param mod whose search it is, for {@code /slop perf}
     * @param key a later search of this mod with an equal key replaces this one
     * @param wanted asked on the server thread; once it says no, the search ends without an answer
     * @param found gets the nearest, or nothing, on the server thread
     * @param failed runs on the server thread if the search broke off; the error is in the log
     * @return false if it can't begin now, because too much is waiting
     */
    public boolean start(
            String mod,
            Object key,
            BooleanSupplier wanted,
            Consumer<Optional<Place>> found,
            Runnable failed) {
        return StructureFinder.start(
                level, from, blocks, only, except, mod, key, wanted, found, failed);
    }
}
