package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.life.SpawnTables;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MobSpawnSettings.class)
abstract class MobSpawnSettingsMixin implements SpawnTables.Carrier {
    @Unique private @Nullable SpawnTables slopBiomes$tables;

    @Override
    public @Nullable SpawnTables slopBiomes$tables() {
        return slopBiomes$tables;
    }

    @Override
    public void slopBiomes$tables(SpawnTables tables) {
        slopBiomes$tables = tables;
    }
}
