package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.world.OwnBiome;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Biome.class)
abstract class BiomeMixin implements OwnBiome.Carrier {
    @Unique private @Nullable OwnBiome slopBiomes$own;

    @Override
    public @Nullable OwnBiome slopBiomes$own() {
        return slopBiomes$own;
    }

    @Override
    public void slopBiomes$own(OwnBiome own) {
        slopBiomes$own = own;
    }
}
