package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Landforms;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the sea and the ground's water and lava out of a landform. */
@Mixin(Aquifer.NoiseBasedAquifer.class)
abstract class AquiferMixin {
    @Shadow @Final private NoiseChunk noiseChunk;
    @Shadow private boolean shouldScheduleFluidUpdate;

    @WrapOperation(
            method = {"computeSubstance", "computeFluid"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;computeFluid(III)Lnet/minecraft/world/level/levelgen/Aquifer$FluidStatus;"))
    private Aquifer.FluidStatus slopBiomes$noSea(
            Aquifer.FluidPicker picker, int x, int y, int z, Operation<Aquifer.FluidStatus> usual) {
        Landforms landforms = ((Terrain.Shaped) noiseChunk).slopBiomes$landforms();
        return landforms != null && y >= -54 && landforms.dry(x, y, z)
                ? new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState())
                : usual.call(picker, x, y, z);
    }

    /** The surface that decides how high the ground's water may stand. */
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
        Landforms landforms = ((Terrain.Shaped) noiseChunk).slopBiomes$landforms();
        // Elsewhere the water stays as it was, also right beside a landform.
        return landforms != null && landforms.inside(cellX, cellZ)
                ? level + (int) Math.floor(landforms.shift(x, z))
                : level;
    }

    /** What is left would run out of the slopes: the ground closes there. */
    @ModifyReturnValue(method = "computeSubstance", at = @At("RETURN"))
    private BlockState slopBiomes$seal(
            BlockState block, @Local(argsOnly = true) DensityFunction.FunctionContext context) {
        if (block == null || block.getFluidState().isEmpty()) {
            return block;
        }
        Landforms landforms = ((Terrain.Shaped) noiseChunk).slopBiomes$landforms();
        int x = context.blockX();
        int y = context.blockY();
        int z = context.blockZ();
        if (landforms == null || y < -54) {
            return block;
        }
        boolean inside = landforms.dry(x, y, z);
        // Water right beside it would run in as soon as something changes there.
        if (!inside
                && !landforms.dry(x - 1, y, z)
                && !landforms.dry(x + 1, y, z)
                && !landforms.dry(x, y, z - 1)
                && !landforms.dry(x, y, z + 1)) {
            return block;
        }
        shouldScheduleFluidUpdate = false;
        return !inside || landforms.underground(x, y, z) ? null : Blocks.AIR.defaultBlockState();
    }
}
