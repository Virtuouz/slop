package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Layers;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A level's climate is there, and what structures it can have isn't worked out yet. */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @WrapOperation(
            method = "<init>",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/chunk/ChunkGenerator;createState(Lnet/minecraft/core/HolderLookup;Lnet/minecraft/world/level/levelgen/RandomState;J)Lnet/minecraft/world/level/chunk/ChunkGeneratorStructureState;"))
    private ChunkGeneratorStructureState slopBiomes$bringLayer(
            ChunkGenerator generator,
            HolderLookup<StructureSet> structures,
            RandomState state,
            long seed,
            Operation<ChunkGeneratorStructureState> create,
            @Local(argsOnly = true) ServerLevel level) {
        if (generator instanceof NoiseBasedChunkGenerator noise) {
            Layers.bring(level, noise, state);
        }
        return create.call(generator, structures, state, seed);
    }
}
