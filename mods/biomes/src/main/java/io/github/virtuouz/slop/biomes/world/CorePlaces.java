package io.github.virtuouz.slop.biomes.world;

import io.github.virtuouz.slop.biomes.data.Places;
import io.github.virtuouz.slop.core.api.biome.BiomePlaces;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Only load the provider if another mod brought a recent enough core. */
public final class CorePlaces {
    private CorePlaces() {}

    public static void register() {
        if (FabricLoader.getInstance().isModLoaded("slop_core")
                && CorePlaces.class
                                .getClassLoader()
                                .getResource(
                                        "io/github/virtuouz/slop/core/api/biome/BiomePlaces.class")
                        != null) {
            Present.register();
        }
    }

    private static final class Present implements BiomePlaces.Provider {
        static void register() {
            BiomePlaces.provide(new Present());
        }

        @Override
        public BiomePlaces.Rules rules(Biome biome, int floorY) {
            OwnBiome own = OwnBiome.of(biome).orElse(null);
            if (own == null || own.places().equals(Places.NONE)) {
                return BiomePlaces.Rules.NONE;
            }
            Places places = own.places();
            return new BiomePlaces.Rules(
                    places.chance().orElse(1.0),
                    places.kinds(),
                    places.styles(),
                    top(own.ground(), floorY));
        }

        private static Optional<BlockState> top(@Nullable GroundBlocks ground, int floorY) {
            BlockState top = ground == null ? null : ground.at(floorY).top;
            if (top == null
                    || top.isAir()
                    || !top.getFluidState().isEmpty()
                    || top.hasBlockEntity()) {
                return Optional.empty();
            }
            return Support.falls(top) ? Support.solid(top) : Optional.of(top);
        }
    }
}
