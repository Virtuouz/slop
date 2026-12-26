package io.github.virtuouz.slop.bosses.shatter.mixin;

import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What was taken from a broken part has to be on the disk before the chunk without it. */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Shadow @Final ServerLevel level;

    /** This one comes again soon, so it can wait until that is written beside the game. */
    @Inject(method = "saveChunkIfNeeded", at = @At("HEAD"), cancellable = true)
    private void slopBosses$mayWait(ChunkHolder holder, CallbackInfoReturnable<Boolean> result) {
        ChunkAccess chunk = holder.getLatestChunk();
        if (chunk != null
                && chunk.isUnsaved()
                && !IslandBreaks.beforeSave(level, chunk.getPos(), false)) {
            result.setReturnValue(false);
        }
    }

    @Inject(
            method = "save(Lnet/minecraft/world/level/chunk/ChunkAccess;)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void slopBosses$beforeSave(ChunkAccess chunk, CallbackInfoReturnable<Boolean> result) {
        if (chunk.isUnsaved() && !IslandBreaks.beforeSave(level, chunk.getPos(), true)) {
            result.setReturnValue(false);
        }
    }
}
