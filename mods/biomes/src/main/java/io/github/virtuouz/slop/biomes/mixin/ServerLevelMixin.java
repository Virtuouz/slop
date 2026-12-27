package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.growth.Grower;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Made when the first chunk asks, as the level's biomes are only complete by then. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin implements Grower.Carrier {
    @Unique private volatile @Nullable Grower slopBiomes$grower;

    @Override
    public Grower slopBiomes$grower() {
        Grower grower = slopBiomes$grower;
        if (grower == null) {
            // Two threads may both make one. They are the same.
            grower = new Grower((ServerLevel) (Object) this);
            slopBiomes$grower = grower;
        }
        return grower;
    }
}
