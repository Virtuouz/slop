package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.SlopBiomes;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.jetbrains.annotations.Nullable;

/** The seeded router for noise chunks only. Climate and aquifer surface probes stay as they are. */
public final class Terrain {
    public interface Carrier {
        @Nullable
        Terrain slopBiomes$terrain();

        void slopBiomes$terrain(Terrain terrain);
    }

    /** Implemented by the noise of a chunk, for those with a landform near. */
    public interface Shaped {
        @Nullable
        Landforms slopBiomes$landforms();
    }

    /** How far away the water of the ground may be decided. */
    private static final int WATER_REACH = 48;

    private final NoiseRouter original;
    private final NoiseRouter shaped;
    private final Landforms landforms;

    private Terrain(NoiseRouter original, Landforms landforms) {
        this.original = original;
        this.landforms = landforms;
        shaped = shaped(original, landforms);
    }

    private static NoiseRouter shaped(NoiseRouter original, Landforms landforms) {
        // Change the depth input to slopes, before cave openings, blending and interpolation.
        // Old chunks can supply biomes of their own in the game's blending zone.
        DensityFunction inland =
                DensityFunctions.rangeChoice(
                        DensityFunctions.blendAlpha(), 1, 2, landforms, DensityFunctions.zero());
        DensityFunction shifted = DensityFunctions.add(original.depth(), inland);
        DensityFunction density =
                original.finalDensity()
                        .mapAll(part -> part.equals(original.depth()) ? shifted : part);
        return new NoiseRouter(
                original.barrierNoise(),
                original.fluidLevelFloodednessNoise(),
                original.fluidLevelSpreadNoise(),
                original.lavaNoise(),
                original.temperature(),
                original.vegetation(),
                original.continents(),
                original.erosion(),
                original.depth(),
                original.ridges(),
                original.initialDensityWithoutJaggedness(),
                density,
                original.veinToggle(),
                original.veinRidged(),
                original.veinGap());
    }

    public static void install(
            Layer layer, Holder<NoiseGeneratorSettings> settings, RandomState state) {
        if (!layer.shapesLand() || !settings.is(NoiseGeneratorSettings.OVERWORLD)) {
            return;
        }
        NoiseSettings cells = settings.value().noiseSettings();
        NoiseRouter router = state.router();
        if (cells.getCellWidth() != 4
                || cells.getCellHeight() != 8
                || settings.value().seaLevel() != 63
                || !contains(router.depth(), DensityFunctions.yClampedGradient(-64, 320, 1.5, -1.5))
                || !contains(router.finalDensity(), router.depth())) {
            SlopBiomes.LOGGER.warn("Unfamiliar Overworld noise, so no land gets a shape");
            return;
        }
        ((Carrier) (Object) state).slopBiomes$terrain(new Terrain(router, layer.shape()));
    }

    private static boolean contains(DensityFunction root, DensityFunction wanted) {
        boolean[] found = {false};
        root.mapAll(part -> {
            found[0] |= part.equals(wanted);
            return part;
        });
        return found[0];
    }

    public static @Nullable Terrain of(RandomState state) {
        return ((Carrier) (Object) state).slopBiomes$terrain();
    }

    public Landforms landforms() {
        return landforms;
    }

    /** Null if a chunk is too far from all of them for its land and water. */
    public @Nullable Landforms near(int chunkX, int chunkZ) {
        return landforms.isNear(chunkX + 8, chunkZ + 8, WATER_REACH) ? landforms : null;
    }

    public NoiseRouter router(NoiseRouter current) {
        return current == original ? shaped : current;
    }

    /** Where the surface that the game expects at a height ends up. */
    public int surface(int x, int y, int z) {
        return y + (int) Math.round(landforms.shift(x, z));
    }
}
