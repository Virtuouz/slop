package io.github.virtuouz.slop.biomes.layer;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;

/** Climate searches for a layer used by the terrain, including its area and rare biome searches. */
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

    /** Give any other biome the tie. If it can win, leave the column alone. */
    boolean certain(int x, int y, int z, Holder<Biome> expected) {
        var index = source.parameters().index;
        var previous = index.lastResult.get();
        try {
            Climate.DistanceMetric<Holder<Biome>> metric =
                    (node, point) -> {
                        long distance = node.distance(point) * 2;
                        return node instanceof Climate.RTree.Leaf<?> leaf && leaf.value == expected
                                ? distance + 1
                                : distance;
                    };
            return index.search(sampler.sample(x, y, z), metric) == expected;
        } finally {
            index.lastResult.set(previous);
        }
    }
}
