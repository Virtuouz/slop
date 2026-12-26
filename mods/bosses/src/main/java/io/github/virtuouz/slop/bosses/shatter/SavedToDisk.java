package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.shatter.mixin.EntityManagerAccessor;
import io.github.virtuouz.slop.bosses.shatter.mixin.EntityStorageAccessor;
import io.github.virtuouz.slop.bosses.shatter.mixin.ServerLevelAccessor;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.server.level.ServerLevel;

/**
 * The game hands what it saves to threads that write it when they get to it. This waits for them.
 */
final class SavedToDisk {
    private SavedToDisk() {}

    /** Done once all that the level has saved so far, blocks and entities, is on the disk. */
    static CompletableFuture<Void> flush(ServerLevel level) {
        var chunks = level.getChunkSource().chunkMap;
        var manager = ((ServerLevelAccessor) level).slopBosses$entityManager();
        CompletableFuture<Void> entities =
                ((EntityManagerAccessor) manager).slopBosses$permanentStorage()
                                instanceof EntityStorageAccessor storage
                        ? storage.slopBosses$simpleRegionStorage().synchronize(true)
                        : CompletableFuture.completedFuture(null);
        return CompletableFuture.runAsync(chunks::flushWorker, Util.ioPool())
                .thenCombine(entities, (a, b) -> null);
    }
}
