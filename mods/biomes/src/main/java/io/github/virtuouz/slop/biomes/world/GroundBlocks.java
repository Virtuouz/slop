package io.github.virtuouz.slop.biomes.world;

import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.jetbrains.annotations.Nullable;

/** The part {@code ground} with its blocks looked up. What is null stays the dimension's. */
public record GroundBlocks(
        @Nullable BlockState top,
        @Nullable BlockState below,
        int depth,
        @Nullable BlockState cliff,
        @Nullable BlockState underWater,
        List<Patch> patches) {
    public record Patch(
            BlockState block,
            ResourceKey<NormalNoise.NoiseParameters> noise,
            double min,
            double max) {}
}
