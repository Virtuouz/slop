package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Landforms;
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
abstract class NoiseChunkMixin implements Terrain.Shaped {
    @Unique private @Nullable Landforms slopBiomes$landforms;

    @Override
    public @Nullable Landforms slopBiomes$landforms() {
        return slopBiomes$landforms;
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
        if (terrain != null) {
            slopBiomes$landforms = terrain.near(blockX, blockZ);
        }
        // Most chunks go on with the game's own functions.
        return slopBiomes$landforms == null ? router : terrain.router(router);
    }
}
