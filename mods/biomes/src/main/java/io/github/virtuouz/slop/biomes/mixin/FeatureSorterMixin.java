package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.biomes.layer.GrowthNumbers;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;

/** See {@link GrowthNumbers}. */
@Mixin(FeatureSorter.class)
abstract class FeatureSorterMixin {
    @WrapMethod(method = "buildFeaturesPerStep")
    private static <T> List<FeatureSorter.StepFeatureData> slopBiomes$gamesFirst(
            List<T> sources,
            Function<T, List<HolderSet<PlacedFeature>>> growth,
            boolean search,
            Operation<List<FeatureSorter.StepFeatureData>> build) {
        return GrowthNumbers.number(sources, some -> build.call(some, growth, search));
    }
}
