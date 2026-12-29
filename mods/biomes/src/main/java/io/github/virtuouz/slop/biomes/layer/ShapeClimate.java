package io.github.virtuouz.slop.biomes.layer;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;

/** The game's map for lands with a shape, the same whoever asks first. */
record ShapeClimate(MultiNoiseBiomeSource source, Climate.Sampler sampler) implements Layer.Usual {
    /** A tie normally goes to the previous result on this thread. Don't inherit or seed that. */
    @Override
    public Holder<Biome> at(int x, int y, int z) {
        var last = source.parameters().index.lastResult;
        var previous = last.get();
        last.set(null);
        try {
            return source.getNoiseBiome(x, y, z, sampler);
        } finally {
            last.set(previous);
        }
    }
}
