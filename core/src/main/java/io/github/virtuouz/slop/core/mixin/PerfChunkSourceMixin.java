package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game's own work on chunks, spawning and telling players of entities, to compare with. */
@Mixin(ServerChunkCache.class)
abstract class PerfChunkSourceMixin {
    @Unique
    private static final Perf.Part slopCore$PERF =
            Perf.part("minecraft", "chunks, spawning, tracking");

    @Inject(method = "tick", at = @At("HEAD"))
    private void slopCore$enter(BooleanSupplier more, boolean chunks, CallbackInfo info) {
        slopCore$PERF.enter();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void slopCore$exit(BooleanSupplier more, boolean chunks, CallbackInfo info) {
        slopCore$PERF.exit();
    }
}
