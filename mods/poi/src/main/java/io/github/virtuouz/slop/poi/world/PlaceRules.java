package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.core.api.biome.BiomePlaces;
import io.github.virtuouz.slop.poi.planner.Recipe;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomState;

/** A snapshot for one draw. Only Present needs the core. */
record PlaceRules(
        double chance,
        Map<String, Double> kinds,
        Map<String, Double> styles,
        Optional<BlockState> top) {
    static final PlaceRules NONE = new PlaceRules(1, Map.of(), Map.of(), Optional.empty());

    private static final boolean AVAILABLE =
            FabricLoader.getInstance().isModLoaded("slop_core")
                    && PlaceRules.class
                                    .getClassLoader()
                                    .getResource(
                                            "io/github/virtuouz/slop/core/api/biome/BiomePlaces.class")
                            != null;

    static PlaceRules at(BiomeSource source, RandomState random, BlockPos middle) {
        if (!AVAILABLE) {
            return NONE;
        }
        Biome biome =
                source.getNoiseBiome(
                                middle.getX() >> 2,
                                middle.getY() >> 2,
                                middle.getZ() >> 2,
                                random.sampler())
                        .value();
        return Present.rules(biome, middle.getY() - 1);
    }

    private static final class Present {
        static PlaceRules rules(Biome biome, int floorY) {
            BiomePlaces.Rules rules = BiomePlaces.rules(biome, floorY);
            return rules == BiomePlaces.Rules.NONE
                    ? NONE
                    : new PlaceRules(rules.chance(), rules.kinds(), rules.styles(), rules.top());
        }
    }

    /** One roll across all attempts and kinds of site, independent of the planner's seed. */
    boolean keeps(long seed, ChunkPos chunk) {
        return chance == 1
                || new SplittableRandom(seed ^ chunk.toLong() ^ 0x57A31ED484C81537L).nextDouble()
                        < chance;
    }

    boolean allows(Recipe recipe) {
        return weight(recipe) > 0;
    }

    private double weight(Recipe recipe) {
        double factor = kinds.isEmpty() ? 1.0 : kinds.getOrDefault(recipe.id(), 0.0);
        return factor / recipe.poi().rarity();
    }

    /** Among allowed recipes, in catalog order. Keep the original draw when there are no rules. */
    Recipe draw(List<Recipe> recipes, RandomSource random) {
        double total = recipes.stream().mapToDouble(this::weight).sum();
        double roll = random.nextDouble() * total;
        for (int i = 0; i < recipes.size() - 1; i++) {
            roll -= weight(recipes.get(i));
            if (roll < 0) {
                return recipes.remove(i);
            }
        }
        return recipes.removeLast();
    }
}
