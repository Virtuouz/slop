package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Caves go through our ground as through the game's. They only know the game's blocks, and would
 * leave a crust of any other hanging over ravines and cave mouths.
 */
@Mixin(WorldCarver.class)
abstract class WorldCarverMixin {
    @ModifyExpressionValue(
            method =
                    "carveBlock(Lnet/minecraft/world/level/levelgen/carver/CarvingContext;Lnet/minecraft/world/level/levelgen/carver/CarverConfiguration;Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/function/Function;Lnet/minecraft/world/level/chunk/CarvingMask;Lnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/world/level/levelgen/Aquifer;Lorg/apache/commons/lang3/mutable/MutableBoolean;)Z",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/carver/WorldCarver;canReplaceBlock(Lnet/minecraft/world/level/levelgen/carver/CarverConfiguration;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean slopBiomes$throughOurGround(
            boolean may,
            @Local(argsOnly = true) ChunkAccess chunk,
            @Local(argsOnly = true) Function<BlockPos, Holder<Biome>> biomes,
            @Local(argsOnly = true, ordinal = 0) BlockPos.MutableBlockPos pos) {
        return may || OwnBiome.laid(chunk.getBlockState(pos), pos, biomes);
    }
}
