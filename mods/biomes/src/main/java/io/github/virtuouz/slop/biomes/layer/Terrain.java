package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.SlopBiomes;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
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

    private final NoiseRouter original;
    private final NoiseRouter shaped;
    private final Raise raise;

    private Terrain(NoiseRouter original, DensityFunction density, Raise raise) {
        this.original = original;
        this.raise = raise;
        shaped =
                new NoiseRouter(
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
            SlopBiomes.LOGGER.warn("Unfamiliar Overworld noise, ignoring shape.raise");
            return;
        }
        Raise raise = new Raise(layer);
        // Change the depth input to slopes, before cave openings, blending and interpolation.
        // Old chunks can supply biomes of their own in the game's blending zone.
        DensityFunction inland =
                DensityFunctions.rangeChoice(
                        DensityFunctions.blendAlpha(), 1, 2, raise, DensityFunctions.zero());
        DensityFunction shifted = DensityFunctions.add(router.depth(), inland);
        DensityFunction density =
                router.finalDensity().mapAll(part -> part.equals(router.depth()) ? shifted : part);
        ((Carrier) (Object) state).slopBiomes$terrain(new Terrain(router, density, raise));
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

    public NoiseRouter router(NoiseRouter current) {
        return current == original ? shaped : current;
    }

    /**
     * Follow the four density corners locally. Changing preliminary levels would reach aquifers.
     */
    public int surface(int x, int y, int z) {
        if (y <= Raise.LOW || y >= Raise.HIGH) {
            return y;
        }
        int i = QuartPos.fromBlock(x);
        int j = QuartPos.fromBlock(z);
        double blocks =
                Mth.lerp2(
                        (x & 3) / 4.0,
                        (z & 3) / 4.0,
                        raise.blocks(i, j),
                        raise.blocks(i + 1, j),
                        raise.blocks(i, j + 1),
                        raise.blocks(i + 1, j + 1));
        return y + (int) Math.round(blocks * Raise.fade(y));
    }
}
