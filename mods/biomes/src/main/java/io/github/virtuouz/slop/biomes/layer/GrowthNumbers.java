package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter.StepFeatureData;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Keeps trees and ores of the game's biomes where they are without us. The game numbers everything
 * that grows in a dimension, and where a thing grows follows from its number. One more biome in
 * between would change most numbers and with them the whole world.
 */
public final class GrowthNumbers {
    private GrowthNumbers() {}

    /**
     * @param sources whose growth is numbered
     * @param usual how the game numbers a list of them
     */
    public static <T> List<StepFeatureData> number(
            List<T> sources, Function<List<T>, List<StepFeatureData>> usual) {
        List<T> ours = sources.stream().filter(GrowthNumbers::isOurs).toList();
        if (ours.isEmpty() || ours.size() == sources.size()) {
            return usual.apply(sources);
        }
        List<StepFeatureData> games =
                usual.apply(sources.stream().filter(source -> !isOurs(source)).toList());
        // Both lists fit every biome on its own, and only the order within a biome matters.
        List<StepFeatureData> added = usual.apply(ours);
        List<StepFeatureData> all = new ArrayList<>();
        for (int step = 0; step < Math.max(games.size(), added.size()); step++) {
            List<PlacedFeature> features = new ArrayList<>(at(games, step));
            for (PlacedFeature feature : at(added, step)) {
                // The numbers are looked up by identity.
                if (features.stream().noneMatch(known -> known == feature)) {
                    features.add(feature);
                }
            }
            all.add(new StepFeatureData(features, Util.createIndexIdentityLookup(features)));
        }
        return List.copyOf(all);
    }

    private static List<PlacedFeature> at(List<StepFeatureData> steps, int step) {
        return step < steps.size() ? steps.get(step).features() : List.of();
    }

    private static boolean isOurs(Object source) {
        return source instanceof Holder<?> holder
                && holder.isBound()
                && holder.value() instanceof Biome biome
                && OwnBiome.of(biome).isPresent();
    }
}
