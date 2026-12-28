package io.github.virtuouz.slop.core.api.biome;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Asked by structure and locate workers. Providers must only read immutable generation data. */
public final class BiomePlaces {
    @FunctionalInterface
    public interface Provider {
        Rules rules(Biome biome, int floorY);
    }

    /**
     * @param chance fraction of starts to keep
     * @param kinds place ids and their weights, empty for all
     * @param styles multipliers on a place's own style weights, missing means one
     * @param top stable ground for the exposed strip around the walls
     */
    public record Rules(
            double chance,
            Map<String, Double> kinds,
            Map<String, Double> styles,
            Optional<BlockState> top) {
        public static final Rules NONE = new Rules(1, Map.of(), Map.of(), Optional.empty());

        public Rules {
            if (!(chance >= 0 && chance <= 1)) {
                throw new IllegalArgumentException("chance must be between 0 and 1");
            }
            Objects.requireNonNull(top);
            kinds = weights(kinds);
            styles = weights(styles);
        }

        private static Map<String, Double> weights(Map<String, Double> weights) {
            for (double weight : weights.values()) {
                if (!(weight >= 0 && weight <= 100)) {
                    throw new IllegalArgumentException("weight must be between 0 and 100");
                }
            }
            return Map.copyOf(weights);
        }
    }

    private static volatile @Nullable Provider provider;

    private BiomePlaces() {}

    public static void provide(Provider places) {
        provider = places;
    }

    public static Rules rules(Biome biome, int floorY) {
        Provider places = provider;
        if (places == null) {
            return Rules.NONE;
        }
        return Guard.get(
                places, () -> Objects.requireNonNull(places.rules(biome, floorY)), Rules.NONE);
    }
}
