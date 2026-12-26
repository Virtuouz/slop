package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.assemble.GrowthOrder;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** "Feature order cycle found": the game stops if two biomes list growth in different orders. */
public final class GrowthOrderGameTest implements FabricGameTest {
    private static final int BIOMES = 200;
    private static final int STEPS = 11;

    @GameTest(template = EMPTY_STRUCTURE)
    public void ourBiomesFitTheGamesAndEachOther(GameTestHelper helper) {
        List<List<List<PlacedFeature>>> all = new ArrayList<>(others(helper));
        long ours =
                biomes(helper).stream()
                        .filter(biome -> OwnBiome.of(biome).isPresent())
                        .peek(biome -> all.add(growth(biome)))
                        .count();
        helper.assertTrue(ours > 3, "Too few biomes from files: " + ours);
        helper.assertTrue(fits(all), "The order has a cycle");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anyBiomesFitTheGamesAndEachOther(GameTestHelper helper) {
        List<List<List<PlacedFeature>>> others = others(helper);
        Registry<PlacedFeature> features =
                helper.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        GrowthOrder<PlacedFeature> order =
                new GrowthOrder<>(others, feature -> features.getKey(feature).toString());
        helper.assertTrue(order.conflicts().isEmpty(), "The game's biomes contradict each other");

        List<PlacedFeature> any =
                features.holders()
                        .sorted((a, b) -> a.key().location().compareTo(b.key().location()))
                        .map(Holder::value)
                        .toList();
        // What the game itself has in a step, or anything at all, in an order drawn for each biome.
        Random random = new Random(383);
        List<List<List<PlacedFeature>>> drawn = new ArrayList<>();
        for (int i = 0; i < BIOMES; i++) {
            List<List<PlacedFeature>> biome = new ArrayList<>();
            for (int step = 0; step < STEPS; step++) {
                int now = step;
                List<PlacedFeature> choice =
                        new ArrayList<>(
                                others.stream()
                                        .filter(other -> now < other.size())
                                        .flatMap(other -> other.get(now).stream())
                                        .distinct()
                                        .toList());
                choice.addAll(any.subList(0, any.size() / 2));
                Collections.shuffle(choice, random);
                biome.add(choice.stream().distinct().limit(random.nextInt(12)).toList());
            }
            drawn.add(biome);
        }

        List<List<List<PlacedFeature>>> asWritten = new ArrayList<>(others);
        asWritten.addAll(drawn);
        helper.assertTrue(!fits(asWritten), "These biomes don't show the problem");

        List<List<List<PlacedFeature>>> sorted = new ArrayList<>(others);
        for (List<List<PlacedFeature>> biome : drawn) {
            List<List<PlacedFeature>> steps = new ArrayList<>();
            for (int step = 0; step < STEPS; step++) {
                steps.add(order.sort(step, biome.get(step)));
            }
            sorted.add(steps);
        }
        helper.assertTrue(fits(sorted), "The order has a cycle");
        Collections.reverse(sorted);
        helper.assertTrue(fits(sorted), "It depends on the order of the biomes");
        helper.succeed();
    }

    /** Whether the game can make one list of them. */
    private static boolean fits(List<List<List<PlacedFeature>>> biomes) {
        try {
            FeatureSorter.buildFeaturesPerStep(
                    biomes,
                    biome ->
                            biome.stream()
                                    .<HolderSet<PlacedFeature>>map(
                                            step -> HolderSet.direct(Holder::direct, step))
                                    .toList(),
                    false);
            return true;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private static List<List<List<PlacedFeature>>> others(GameTestHelper helper) {
        return biomes(helper).stream()
                .filter(biome -> OwnBiome.of(biome).isEmpty())
                .map(GrowthOrderGameTest::growth)
                .toList();
    }

    private static List<Biome> biomes(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).stream()
                .toList();
    }

    private static List<List<PlacedFeature>> growth(Biome biome) {
        return biome.getGenerationSettings().features().stream()
                .map(step -> step.stream().map(Holder::value).toList())
                .toList();
    }
}
