package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.world.GroundRule;
import io.github.virtuouz.slop.biomes.world.Support;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Where our biomes are, and their ground, in every dimension of this kind. The dimension's settings
 * stay as they are, as a world may save them.
 */
@Mixin(NoiseBasedChunkGenerator.class)
abstract class NoiseBasedChunkGeneratorMixin extends ChunkGenerator {
    private NoiseBasedChunkGeneratorMixin(BiomeSource source) {
        super(source);
    }

    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;

    @ModifyExpressionValue(
            method =
                    "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/blending/Blender;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;surfaceRule()Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;"))
    private SurfaceRules.RuleSource slopBiomes$ground(SurfaceRules.RuleSource rule) {
        return new GroundRule(rule, settings.value(), false);
    }

    @ModifyExpressionValue(
            method = "applyCarvers",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;surfaceRule()Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;"))
    private SurfaceRules.RuleSource slopBiomes$groundInCaves(SurfaceRules.RuleSource rule) {
        return new GroundRule(rule, settings.value(), true);
    }

    /** The game's own sand hangs over caves until something touches it. Ours doesn't. */
    @Inject(method = "applyCarvers", at = @At("TAIL"))
    private void slopBiomes$holdUp(
            WorldGenRegion region,
            long seed,
            RandomState random,
            BiomeManager biomes,
            StructureManager structures,
            ChunkAccess chunk,
            GenerationStep.Carving step,
            CallbackInfo info) {
        Support.holdUp(
                chunk,
                ((ProtoChunk) chunk).getOrCreateCarvingMask(step),
                biomes.withDifferentSource(
                        (x, y, z) -> biomeSource.getNoiseBiome(x, y, z, random.sampler())),
                settings.value());
    }

    /** A chunk has a climate of its own that remembers what it worked out. */
    @ModifyExpressionValue(
            method = "doCreateBiomes",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/NoiseChunk;cachedClimateSampler(Lnet/minecraft/world/level/levelgen/NoiseRouter;Ljava/util/List;)Lnet/minecraft/world/level/biome/Climate$Sampler;"))
    private Climate.Sampler slopBiomes$withLayer(
            Climate.Sampler climate, @Local(argsOnly = true) RandomState state) {
        ((Layer.Carrier) (Object) climate).slopBiomes$layer(Layer.of(state.sampler()));
        return climate;
    }
}
