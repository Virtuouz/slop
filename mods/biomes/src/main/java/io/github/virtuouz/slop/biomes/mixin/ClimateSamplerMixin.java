package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.layer.Layer;
import net.minecraft.world.level.biome.Climate;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Whoever asks for a biome brings its level's climate, so the layer comes along with it. */
@Mixin(Climate.Sampler.class)
abstract class ClimateSamplerMixin implements Layer.Carrier {
    @Unique private @Nullable Layer slopBiomes$layer;

    @Override
    public @Nullable Layer slopBiomes$layer() {
        return slopBiomes$layer;
    }

    @Override
    public void slopBiomes$layer(@Nullable Layer layer) {
        slopBiomes$layer = layer;
    }
}
