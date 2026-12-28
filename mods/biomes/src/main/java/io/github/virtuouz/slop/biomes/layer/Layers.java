package io.github.virtuouz.slop.biomes.layer;

import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableSet;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** Brings the layer into a level as it is made, before anything asks for its biomes. */
public final class Layers {
    /** Implemented by the kinds of biome source that ask the layer. */
    public interface Asking {}

    /** Implemented by every {@link BiomeSource}: which of ours it has beside its own. */
    public interface Possible {
        void slopBiomes$add(List<Holder<Biome>> ours);
    }

    /** As much larger as the biomes of the game's world type "Large Biomes" are. */
    private static final double LARGE = 4;

    private Layers() {}

    /**
     * @param state the level's own
     */
    public static void bring(
            ServerLevel level, NoiseBasedChunkGenerator generator, RandomState state) {
        BiomeSource source = generator.getBiomeSource();
        if (!(source instanceof Asking)) {
            return;
        }
        RegistryAccess access = level.registryAccess();
        List<Holder<Biome>> placeable =
                SlopBiomes.placeable(access).stream().map(own -> holder(access, own)).toList();
        if (placeable.isEmpty()) {
            return;
        }
        long seed = level.getSeed();
        // The same once more and without the layer, for the game's own choice. Copying the climate
        // instead would lose what other mods hang on it.
        RandomState withoutUs =
                RandomState.create(
                        generator.generatorSettings().value(),
                        access.lookupOrThrow(Registries.NOISE),
                        seed);
        boolean large = generator.generatorSettings().is(NoiseGeneratorSettings.LARGE_BIOMES);
        Layer layer =
                LayerMaker.make(
                        access.registryOrThrow(Registries.BIOME),
                        placeable,
                        new LayerMaker.Dimension(
                                level.dimension(),
                                source,
                                withoutUs.sampler(),
                                seed,
                                large ? LARGE : 1,
                                level.getMaxBuildHeight()),
                        SlopBiomes.settings());
        if (layer == null) {
            return;
        }
        Terrain.install(layer, generator.generatorSettings(), state);
        attach(generator, state, layer);
        SlopBiomes.LOGGER.info(
                "{} has {} biomes from files", level.dimension().location(), layer.biomes().size());
    }

    /** The timing run also needs the same biomes on a second level without terrain changes. */
    public static void attach(NoiseBasedChunkGenerator generator, RandomState state, Layer layer) {
        BiomeSource source = generator.getBiomeSource();
        ((Layer.Carrier) (Object) state.sampler()).slopBiomes$layer(layer);
        ((Possible) source).slopBiomes$add(layer.biomes());
        // A world that was just created has made this list already, without ours.
        generator.featuresPerStep =
                Suppliers.memoize(() ->
                        FeatureSorter.buildFeaturesPerStep(
                                List.copyOf(source.possibleBiomes()),
                                biome -> generator.generationSettingsGetter.apply(biome).features(),
                                true));
    }

    private static Holder<Biome> holder(RegistryAccess access, OwnBiome own) {
        return access.registryOrThrow(Registries.BIOME)
                .getHolderOrThrow(ResourceKey.create(Registries.BIOME, own.id()));
    }

    /** The game's come first, so that they keep their order. */
    public static Set<Holder<Biome>> together(Set<Holder<Biome>> usual, List<Holder<Biome>> ours) {
        return ImmutableSet.<Holder<Biome>>builder().addAll(usual).addAll(ours).build();
    }
}
