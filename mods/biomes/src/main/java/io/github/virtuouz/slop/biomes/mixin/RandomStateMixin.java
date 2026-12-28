package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.layer.Terrain;
import io.github.virtuouz.slop.biomes.world.GroundNoise;
import net.minecraft.world.level.levelgen.RandomState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Everything random about a level's land hangs here, and so does our noise. */
@Mixin(RandomState.class)
abstract class RandomStateMixin implements GroundNoise.Carrier, Terrain.Carrier {
    @Unique private volatile @Nullable Terrain slopBiomes$terrain;
    @Unique private volatile @Nullable GroundNoise slopBiomes$noise;

    @Override
    public @Nullable GroundNoise slopBiomes$noise() {
        return slopBiomes$noise;
    }

    @Override
    public void slopBiomes$noise(GroundNoise noise) {
        slopBiomes$noise = noise;
    }

    @Override
    public @Nullable Terrain slopBiomes$terrain() {
        return slopBiomes$terrain;
    }

    @Override
    public void slopBiomes$terrain(Terrain terrain) {
        slopBiomes$terrain = terrain;
    }
}
