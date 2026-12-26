package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.data.Location.Spot;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * One of our biomes in one dimension.
 *
 * @param takes by kind of land, whether it may take its place
 * @param every for a rare one, across how many blocks there is one of it. 0 for an ordinary one.
 * @param kept for a rare one, which part of its areas it really gets, as all rare ones together may
 *     be too many
 */
record Placed(
        String id,
        Holder<Biome> biome,
        Spot spot,
        boolean[] takes,
        double every,
        double kept,
        long seed) {
    boolean rare() {
        return every > 0;
    }

    int size() {
        return spot.size().ordinal();
    }

    Placed withKept(double part) {
        return new Placed(id, biome, spot, takes, every, part, seed);
    }
}
