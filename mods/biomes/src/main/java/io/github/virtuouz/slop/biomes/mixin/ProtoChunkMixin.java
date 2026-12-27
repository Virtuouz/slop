package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.growth.BareLand;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ProtoChunk.class)
abstract class ProtoChunkMixin implements BareLand.Carrier {
    @Unique private volatile @Nullable BareLand slopBiomes$bareLand;

    @Override
    public @Nullable BareLand slopBiomes$bareLand() {
        return slopBiomes$bareLand;
    }

    @Override
    public void slopBiomes$bareLand(@Nullable BareLand land) {
        slopBiomes$bareLand = land;
    }
}
