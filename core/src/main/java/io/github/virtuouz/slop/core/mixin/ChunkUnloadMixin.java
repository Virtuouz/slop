package io.github.virtuouz.slop.core.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a stopping server from hanging before its worlds are saved. The fault is the game's own.
 *
 * <p>A chunk that waits to be unloaded can be asked for again. The unload it had queued then has
 * nothing left to do, but puts itself back in the queue for as long as something is made or loaded
 * around the chunk. A server that stops, or saves with a flush, works on that queue until it is
 * empty. So it never gets to the loading that the chunk waits for, and goes round for ever.
 */
@Mixin(ChunkMap.class)
abstract class ChunkUnloadMixin {
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;

    /**
     * Only the unload of a chunk that still waits for it is queued. The game queues a new one each
     * time a chunk starts to wait, so no chunk stays loaded or unsaved for this.
     *
     * <p>Not required: a mod that replaces this part of the game has nothing here to fix.
     */
    @Inject(method = "scheduleUnload", at = @At("HEAD"), cancellable = true, require = 0)
    private void slopCore$onlyWhileWaiting(long pos, ChunkHolder holder, CallbackInfo info) {
        if (pendingUnloads.get(pos) != holder) {
            info.cancel();
        }
    }
}
