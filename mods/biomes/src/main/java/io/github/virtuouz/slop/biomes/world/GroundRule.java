package io.github.virtuouz.slop.biomes.world;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * Lays the ground of our biomes over what the dimension's own rules say. Everywhere else it passes
 * those on as they are. It only exists while a chunk is made and is never saved.
 *
 * @param settings the dimension's
 * @param carving whether it is only asked for the floor of a cave that opens the ground
 */
public record GroundRule(
        SurfaceRules.RuleSource dimension, NoiseGeneratorSettings settings, boolean carving)
        implements SurfaceRules.RuleSource {
    @Override
    public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
        throw new UnsupportedOperationException("only for making chunks");
    }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        return new GroundLayer(dimension.apply(context), context, settings, carving);
    }
}
