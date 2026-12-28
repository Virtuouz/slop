package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.growth.BareLand;
import io.github.virtuouz.slop.biomes.growth.Grower;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Caves and ravines are the last that changes the land itself. */
@Mixin(ChunkStatusTasks.class)
abstract class ChunkStatusTasksMixin {
    @Inject(method = "generateCarvers", at = @At("RETURN"))
    private static void slopBiomes$noteLand(
            WorldGenContext context,
            ChunkStep step,
            StaticCache2D<GenerationChunkHolder> chunks,
            ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> done) {
        Grower grower = Grower.of(context.level());
        if (!grower.idle() && chunk instanceof BareLand.Carrier carrier) {
            carrier.slopBiomes$bareLand(BareLand.note(chunk, grower.ceiling()));
        }
    }
}
