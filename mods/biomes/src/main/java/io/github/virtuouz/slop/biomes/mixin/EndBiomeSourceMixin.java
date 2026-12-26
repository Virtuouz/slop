package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.Layers;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import org.spongepowered.asm.mixin.Mixin;

/**
 * As {@link AskingBiomeSourceMixin}, but around the whole method: Fabric API leaves it early each
 * time, so code before the return would never run. That costs some memory for each call, which is
 * why the other dimensions do without.
 */
@Mixin(value = TheEndBiomeSource.class, priority = 1500)
abstract class EndBiomeSourceMixin implements Layers.Asking {
    @WrapMethod(
            method =
                    "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;")
    private Holder<Biome> slopBiomes$ask(
            int x, int y, int z, Climate.Sampler climate, Operation<Holder<Biome>> game) {
        Holder<Biome> usual = game.call(x, y, z, climate);
        Layer layer = Layer.of(climate);
        return layer == null ? usual : layer.at(x, y, z, usual);
    }
}
