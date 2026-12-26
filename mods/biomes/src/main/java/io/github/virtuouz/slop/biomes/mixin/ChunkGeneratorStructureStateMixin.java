package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.biomes.layer.Layer;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Strongholds look for their places on the game's own map. The game works these out again at every
 * start, so in a world that is there already they would move away from the strongholds that stand.
 */
@Mixin(ChunkGeneratorStructureState.class)
abstract class ChunkGeneratorStructureStateMixin {
    @ModifyExpressionValue(
            method = "*",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/RandomState;sampler()Lnet/minecraft/world/level/biome/Climate$Sampler;"))
    private Climate.Sampler slopBiomes$usualMap(Climate.Sampler climate) {
        Layer layer = Layer.of(climate);
        return layer == null ? climate : layer.withoutUs();
    }
}
