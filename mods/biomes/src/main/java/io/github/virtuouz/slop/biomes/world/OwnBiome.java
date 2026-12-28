package io.github.virtuouz.slop.biomes.world;

import io.github.virtuouz.slop.biomes.data.Atmosphere;
import io.github.virtuouz.slop.biomes.data.Location;
import io.github.virtuouz.slop.biomes.data.Places;
import io.github.virtuouz.slop.biomes.data.Shape;
import io.github.virtuouz.slop.biomes.growth.Kind;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What one of our biomes has that the game's biomes don't. It hangs on the biome itself, so it is
 * there wherever the biome is, and gone with it.
 *
 * @param whole false for a stand-in: the file has a mistake, and the biome is only there so that
 *     land and files that name it don't break. New land never gets it.
 * @param ground null if it has the dimension's own
 * @param shape what is done to the land's heights
 * @param places preferences for generating places
 * @param location where new land gets it
 * @param atmosphere extra effects for players with the mod
 * @param things trees, rocks and more from parts that stand there
 */
public record OwnBiome(
        ResourceLocation id,
        boolean whole,
        @Nullable GroundBlocks ground,
        Shape shape,
        Places places,
        Location location,
        Atmosphere atmosphere,
        List<Kind> things) {
    public OwnBiome(
            ResourceLocation id,
            boolean whole,
            @Nullable GroundBlocks ground,
            Places places,
            Location location) {
        this(id, whole, ground, new Shape(0, Optional.empty()), places, location, Atmosphere.NONE, List.of());
    }

    public double raise() {
        return shape.raise();
    }

    /** Implemented by every {@link Biome}, through a mixin. */
    public interface Carrier {
        @Nullable
        OwnBiome slopBiomes$own();

        void slopBiomes$own(OwnBiome own);
    }

    /** Empty for the game's biomes and those of other mods. */
    public static Optional<OwnBiome> of(Biome biome) {
        return Optional.ofNullable(((Carrier) (Object) biome).slopBiomes$own());
    }

    static @Nullable GroundBlocks groundOf(Biome biome) {
        OwnBiome own = ((Carrier) (Object) biome).slopBiomes$own();
        return own == null ? null : own.ground;
    }

    /** Whether the ground of a biome of ours has this block and so may have laid it here. */
    public static boolean laid(
            BlockState block, BlockPos pos, Function<BlockPos, Holder<Biome>> biomes) {
        if (block.isAir() || !block.getFluidState().isEmpty() || block.is(Blocks.BEDROCK)) {
            return false;
        }
        GroundBlocks ground = groundOf(biomes.apply(pos).value());
        return ground != null && ground.has(block.getBlock());
    }

    public void attach(Biome biome) {
        ((Carrier) (Object) biome).slopBiomes$own(this);
    }
}
