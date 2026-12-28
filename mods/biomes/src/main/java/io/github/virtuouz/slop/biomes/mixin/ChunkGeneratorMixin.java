package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.growth.Grower;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Our things grow after structures, lakes and ores and before the game's trees and grass. They are
 * no features, so nothing that the game grows gets another number and moves.
 */
@Mixin(ChunkGenerator.class)
abstract class ChunkGeneratorMixin {
    @Inject(
            method = "applyBiomeDecoration",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/StructureManager;shouldGenerateStructures()Z"))
    private void slopBiomes$grow(
            WorldGenLevel level,
            ChunkAccess chunk,
            StructureManager structures,
            CallbackInfo info,
            @Local(ordinal = 2) int step) {
        if (step == GenerationStep.Decoration.VEGETAL_DECORATION.ordinal()) {
            Grower grower = Grower.of(level.getLevel());
            if (!grower.idle()) {
                grower.grow(level, chunk.getPos());
            }
        }
    }
}
