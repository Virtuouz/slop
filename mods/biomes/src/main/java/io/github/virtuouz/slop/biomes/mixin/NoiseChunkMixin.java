package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Basins;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Both the single column for a structure and the whole chunk go through this constructor. */
@Mixin(NoiseChunk.class)
abstract class NoiseChunkMixin implements Terrain.Hollow {
    @Unique private @Nullable Basins slopBiomes$basins;

    @Override
    public @Nullable Basins slopBiomes$basins() {
        return slopBiomes$basins;
    }

    @ModifyExpressionValue(
            method = "<init>",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/RandomState;router()Lnet/minecraft/world/level/levelgen/NoiseRouter;"))
    private NoiseRouter slopBiomes$shape(
            NoiseRouter router,
            @Local(argsOnly = true) RandomState state,
            @Local(argsOnly = true, ordinal = 1) int blockX,
            @Local(argsOnly = true, ordinal = 2) int blockZ) {
        Terrain terrain = Terrain.of(state);
        if (terrain == null) {
            return router;
        }
        // The aquifer asks about cells some way outside of the chunk.
        if (!terrain.basins.near(blockX + 8, blockZ + 8, 48).isEmpty()) {
            slopBiomes$basins = terrain.basins;
        }
        return terrain.router(router, blockX, blockZ);
    }
}
