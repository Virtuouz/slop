package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Basins;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Trial: the sea doesn't fill a basin, and the ground's water knows how low the land is there. */
@Mixin(Aquifer.NoiseBasedAquifer.class)
abstract class AquiferMixin {
    @Shadow @Final private NoiseChunk noiseChunk;

    @WrapOperation(
            method = {"computeSubstance", "computeFluid"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;computeFluid(III)Lnet/minecraft/world/level/levelgen/Aquifer$FluidStatus;"))
    private Aquifer.FluidStatus slopBiomes$dry(
            Aquifer.FluidPicker picker, int x, int y, int z, Operation<Aquifer.FluidStatus> usual) {
        Basins basins = ((Terrain.Hollow) noiseChunk).slopBiomes$basins();
        return basins != null && y >= -54 && basins.inside(x, z)
                ? new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState())
                : usual.call(picker, x, y, z);
    }

    @WrapOperation(
            method = "computeFluid",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/NoiseChunk;preliminarySurfaceLevel(II)I"))
    private int slopBiomes$surface(
            NoiseChunk chunk,
            int x,
            int z,
            Operation<Integer> usual,
            @Local(argsOnly = true, ordinal = 0) int cellX,
            @Local(argsOnly = true, ordinal = 2) int cellZ) {
        int level = usual.call(chunk, x, z);
        Basins basins = ((Terrain.Hollow) noiseChunk).slopBiomes$basins();
        return basins != null && basins.inside(cellX, cellZ)
                ? level + (int) basins.shift(QuartPos.fromBlock(x), QuartPos.fromBlock(z))
                : level;
    }
}
