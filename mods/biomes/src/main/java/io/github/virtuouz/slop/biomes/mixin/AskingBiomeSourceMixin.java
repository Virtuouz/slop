package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.Layers;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * After the game's choice, and after what other mods make of it, hence the late priority. Worlds
 * with any other kind of source, such as superflat ones, stay as they are.
 */
@Mixin(
        value = {MultiNoiseBiomeSource.class, TheEndBiomeSource.class},
        priority = 1500)
abstract class AskingBiomeSourceMixin implements Layers.Asking {
    @ModifyReturnValue(
            method =
                    "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
            at = @At("RETURN"))
    private Holder<Biome> slopBiomes$ask(
            Holder<Biome> usual,
            @Local(argsOnly = true, ordinal = 0) int x,
            @Local(argsOnly = true, ordinal = 1) int y,
            @Local(argsOnly = true, ordinal = 2) int z,
            @Local(argsOnly = true) Climate.Sampler climate) {
        Layer layer = Layer.of(climate);
        return layer == null ? usual : layer.at(x, y, z, usual);
    }
}
