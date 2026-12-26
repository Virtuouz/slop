package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.biomes.layer.Layers;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The biomes that a dimension can have include ours, for structures, growth and commands. */
@Mixin(BiomeSource.class)
abstract class BiomeSourceMixin implements Layers.Possible {
    @Unique private List<Holder<Biome>> slopBiomes$ours = List.of();

    @Unique private volatile Together slopBiomes$together = new Together(Set.of(), Set.of());

    /** Remembered, as every chunk asks. */
    @Unique
    private record Together(Set<Holder<Biome>> usual, Set<Holder<Biome>> all) {}

    @Override
    public void slopBiomes$add(List<Holder<Biome>> ours) {
        // Two levels can share a source.
        slopBiomes$ours =
                Stream.concat(slopBiomes$ours.stream(), ours.stream()).distinct().toList();
        slopBiomes$together = new Together(Set.of(), Set.of());
    }

    @WrapMethod(method = "possibleBiomes")
    private Set<Holder<Biome>> slopBiomes$withOurs(Operation<Set<Holder<Biome>>> game) {
        Set<Holder<Biome>> usual = game.call();
        if (slopBiomes$ours.isEmpty()) {
            return usual;
        }
        Together together = slopBiomes$together;
        if (together.usual != usual) {
            together = new Together(usual, Layers.together(usual, slopBiomes$ours));
            slopBiomes$together = together;
        }
        return together.all;
    }
}
