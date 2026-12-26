package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.shatter.mixin.EntityManagerAccessor;
import io.github.virtuouz.slop.bosses.shatter.mixin.EntityStorageAccessor;
import io.github.virtuouz.slop.bosses.shatter.mixin.ServerLevelAccessor;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The game hands what it saves to threads that write it when they get to it. This waits for them.
 */
final class SavedToDisk {
    private SavedToDisk() {}

    /** Done once all that the level has saved so far, blocks and entities, is on the disk. */
    static CompletableFuture<Void> flush(ServerLevel level) {
        var chunks = level.getChunkSource().chunkMap;
        SimpleRegionStorage storage = entities(level);
        CompletableFuture<Void> entities =
                storage == null
                        ? CompletableFuture.completedFuture(null)
                        : storage.synchronize(true);
        return CompletableFuture.runAsync(chunks::flushWorker, Util.ioPool())
                .thenCombine(entities, (a, b) -> null);
    }

    /** Waits until all entities that were saved so far are on the disk. */
    static void waitForEntities(ServerLevel level) {
        SimpleRegionStorage storage = entities(level);
        if (storage != null) {
            try {
                storage.synchronize(true).join();
            } catch (RuntimeException e) {
                SlopBosses.LOGGER.error("Can't save entities of {}", level.dimension(), e);
            }
        }
    }

    /**
     * A chunk as it is on the disk, or empty if it was never saved. Not on the thread that writes.
     *
     * @throws RuntimeException if it can't be read
     */
    static CompoundTag chunk(ServerLevel level, ChunkPos at) {
        return level.getChunkSource().chunkMap.read(at).join().orElseGet(CompoundTag::new);
    }

    /** The entities that the disk has in a chunk, also those that ride others. */
    static Set<UUID> entities(ServerLevel level, ChunkPos at) {
        SimpleRegionStorage storage = entities(level);
        Set<UUID> found = new HashSet<>();
        if (storage != null) {
            CompoundTag saved = storage.read(at).join().orElseGet(CompoundTag::new);
            names(saved.getList("Entities", Tag.TAG_COMPOUND), found);
        }
        return found;
    }

    private static void names(ListTag entities, Set<UUID> into) {
        for (Tag entry : entities) {
            CompoundTag entity = (CompoundTag) entry;
            if (entity.hasUUID("UUID")) {
                into.add(entity.getUUID("UUID"));
            }
            names(entity.getList("Passengers", Tag.TAG_COMPOUND), into);
        }
    }

    /**
     * Saves the entities of a chunk now, apart from the rest of the world. Nothing happens if they
     * aren't loaded, or if somebody has turned saving off.
     */
    static void save(ServerLevel level, ChunkPos at) {
        if (!level.noSave && level.areEntitiesLoaded(at.toLong())) {
            var manager = ((ServerLevelAccessor) level).slopBosses$entityManager();
            ((EntityManagerAccessor) manager).slopBosses$store(at.toLong(), entity -> {});
        }
    }

    @Nullable
    private static SimpleRegionStorage entities(ServerLevel level) {
        var manager = ((ServerLevelAccessor) level).slopBosses$entityManager();
        return ((EntityManagerAccessor) manager).slopBosses$permanentStorage()
                        instanceof EntityStorageAccessor storage
                ? storage.slopBosses$simpleRegionStorage()
                : null;
    }
}
