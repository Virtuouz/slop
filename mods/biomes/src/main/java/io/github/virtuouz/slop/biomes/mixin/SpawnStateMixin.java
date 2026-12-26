package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.life.SpawnTables;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The density cost of a new mob comes from the current table too. */
@Mixin(NaturalSpawner.SpawnState.class)
abstract class SpawnStateMixin {
    @ModifyExpressionValue(
            method = {"canSpawn", "afterSpawn"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/biome/Biome;getMobSettings()Lnet/minecraft/world/level/biome/MobSpawnSettings;"))
    private MobSpawnSettings slopBiomes$cost(
            MobSpawnSettings settings, @Local(argsOnly = true) ChunkAccess chunk) {
        return chunk instanceof LevelChunk loaded
                ? SpawnTables.current(settings, loaded.getLevel())
                : settings;
    }
}
