package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.carver.NetherWorldCarver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Like {@link WorldCarverMixin}, for the Nether's caves, which have a way of their own. */
@Mixin(NetherWorldCarver.class)
abstract class NetherWorldCarverMixin {
    @ModifyExpressionValue(
            method =
                    "carveBlock(Lnet/minecraft/world/level/levelgen/carver/CarvingContext;Lnet/minecraft/world/level/levelgen/carver/CaveCarverConfiguration;Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/function/Function;Lnet/minecraft/world/level/chunk/CarvingMask;Lnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/world/level/levelgen/Aquifer;Lorg/apache/commons/lang3/mutable/MutableBoolean;)Z",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/carver/NetherWorldCarver;canReplaceBlock(Lnet/minecraft/world/level/levelgen/carver/CarverConfiguration;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean slopBiomes$throughOurGround(
            boolean may,
            @Local(argsOnly = true) ChunkAccess chunk,
            @Local(argsOnly = true) Function<BlockPos, Holder<Biome>> biomes,
            @Local(argsOnly = true, ordinal = 0) BlockPos.MutableBlockPos pos) {
        return may || OwnBiome.laid(chunk.getBlockState(pos), pos, biomes);
    }
}
