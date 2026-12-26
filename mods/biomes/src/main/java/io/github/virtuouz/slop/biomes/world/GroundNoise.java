package io.github.virtuouz.slop.biomes.world;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.jetbrains.annotations.Nullable;

/**
 * The noise that patches, bands and heights of our ground follow. One for each dimension of a
 * world; whoever asks adds an offset of its own, so that no two things lie in the same places.
 */
public final class GroundNoise {
    /** Implemented by every {@link RandomState}, through a mixin. */
    public interface Carrier {
        @Nullable
        GroundNoise slopBiomes$noise();

        void slopBiomes$noise(GroundNoise noise);
    }

    /** Two octaves: large spots with uneven rims. */
    private static final NormalNoise.NoiseParameters KIND =
            new NormalNoise.NoiseParameters(0, 1, 1);

    /** How far a frayed rim reaches, in values of the noise. */
    private static final double FRAY = 0.4;

    private static final int SAMPLES = 1 << 15;

    private final NormalNoise noise;
    private final long seed;

    private GroundNoise(RandomSource random) {
        noise = NormalNoise.create(random, KIND);
        seed = random.nextLong();
    }

    /** Threads may make it at the same time, and make the same. */
    static GroundNoise of(RandomState random) {
        Carrier carrier = (Carrier) (Object) random;
        GroundNoise noise = carrier.slopBiomes$noise();
        if (noise == null) {
            noise =
                    new GroundNoise(
                            random.getOrCreateRandomFactory(
                                            ResourceLocation.fromNamespaceAndPath(
                                                    "slop_biomes", "ground"))
                                    .at(0, 0, 0));
            carrier.slopBiomes$noise(noise);
        }
        return noise;
    }

    /** Smooth, mostly between -1 and 1. */
    double at(double x, double z) {
        return noise.getValue(x, 0, z);
    }

    /** Another number for each block, from 0 to just under 1. */
    double grain(int x, int z, long salt) {
        long h = seed ^ salt;
        h = (h ^ x * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 32 ^ z * 0xC2B2AE3D27D4EB4FL) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) * 0x1.0p-53;
    }

    static double frayed(double value, double grain) {
        return value + (grain - 0.5) * FRAY;
    }

    /**
     * Which values of the noise a share of the land has: above the result for spots, and nearer to
     * 0 than the result for veins.
     */
    static double limit(double share, boolean veins, boolean frayed) {
        double[] sorted =
                veins
                        ? frayed ? Values.FRAYED_VEINS : Values.VEINS
                        : frayed ? Values.FRAYED_SPOTS : Values.SPOTS;
        double part = veins ? share : 1 - share;
        if (part <= 0 || part >= 1) {
            return part <= 0 ? -Double.MAX_VALUE : Double.MAX_VALUE;
        }
        return sorted[(int) (part * SAMPLES)];
    }

    /** Values of the noise at many places, in order. The same in every game. */
    private static final class Values {
        private static final double[] SPOTS = sorted(false, value -> value);
        private static final double[] VEINS = sorted(false, Math::abs);
        private static final double[] FRAYED_SPOTS = sorted(true, value -> value);
        private static final double[] FRAYED_VEINS = sorted(true, Math::abs);

        private static double[] sorted(boolean frayed, DoubleUnaryOperator kind) {
            double[] values = new double[SAMPLES];
            RandomSource random = RandomSource.create(376);
            // More than one noise, as each has its own peaks.
            GroundNoise noise = null;
            for (int i = 0; i < SAMPLES; i++) {
                if (i % 512 == 0) {
                    noise = new GroundNoise(random.fork());
                }
                double value = noise.at(random.nextDouble() * 4096, random.nextDouble() * 4096);
                values[i] = kind.applyAsDouble(frayed ? frayed(value, random.nextDouble()) : value);
            }
            Arrays.sort(values);
            return values;
        }
    }
}
