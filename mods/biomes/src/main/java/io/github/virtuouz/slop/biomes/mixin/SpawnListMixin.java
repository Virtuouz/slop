package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.life.SpawnTables;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Both the draw and its check, after structures have had first choice. */
@Mixin(ChunkGenerator.class)
abstract class SpawnListMixin {
    @ModifyExpressionValue(
            method = "getMobsAt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/biome/Biome;getMobSettings()Lnet/minecraft/world/level/biome/MobSpawnSettings;"))
    private MobSpawnSettings slopBiomes$spawns(
            MobSpawnSettings settings, @Local(argsOnly = true) StructureManager structures) {
        return structures.level instanceof ServerLevelAccessor world
                ? SpawnTables.current(settings, world.getLevel())
                : settings;
    }
}
