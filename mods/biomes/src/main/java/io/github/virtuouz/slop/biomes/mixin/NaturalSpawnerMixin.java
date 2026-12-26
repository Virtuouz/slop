package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.virtuouz.slop.biomes.life.LimitedSpawn;
import io.github.virtuouz.slop.biomes.life.SpawnTables;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MobSpawnSettings.MobSpawnCost;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnerMixin {
    /** The cost of mobs already there. This call is in the lambda in createState. */
    @WrapOperation(
            method = "*",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/biome/MobSpawnSettings;getMobSpawnCost(Lnet/minecraft/world/entity/EntityType;)Lnet/minecraft/world/level/biome/MobSpawnSettings$MobSpawnCost;"))
    private static @Nullable MobSpawnCost slopBiomes$cost(
            MobSpawnSettings settings,
            EntityType<?> type,
            Operation<MobSpawnCost> cost,
            @Local(argsOnly = true) LevelChunk chunk) {
        return cost.call(SpawnTables.current(settings, chunk.getLevel()), type);
    }

    @ModifyReturnValue(method = "isValidSpawnPostitionForType", at = @At("RETURN"))
    private static boolean slopBiomes$limit(
            boolean valid,
            @Local(argsOnly = true) ServerLevel level,
            @Local(argsOnly = true) SpawnerData entry,
            @Local(argsOnly = true) BlockPos.MutableBlockPos pos) {
        return valid && (!(entry instanceof LimitedSpawn limited) || limited.allows(level, pos));
    }

    @ModifyExpressionValue(
            method = "spawnMobsForChunkGeneration",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/biome/Biome;getMobSettings()Lnet/minecraft/world/level/biome/MobSpawnSettings;"))
    private static MobSpawnSettings slopBiomes$animals(
            MobSpawnSettings settings, @Local(argsOnly = true) ServerLevelAccessor world) {
        return SpawnTables.current(settings, world.getLevel());
    }

    /** The last check before adding an animal. New chunks don't have a live entity list yet. */
    @ModifyExpressionValue(
            method = "spawnMobsForChunkGeneration",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Mob;checkSpawnObstruction(Lnet/minecraft/world/level/LevelReader;)Z"))
    private static boolean slopBiomes$animalLimit(
            boolean valid,
            @Local SpawnerData entry,
            @Share("animals") LocalRef<Map<EntityType<?>, Integer>> animals) {
        if (!valid || !(entry instanceof LimitedSpawn limited)) {
            return valid;
        }
        if (animals.get() == null) {
            animals.set(new HashMap<>());
        }
        int count = animals.get().getOrDefault(entry.type, 0);
        if (!limited.allows(count)) {
            return false;
        }
        animals.get().put(entry.type, count + 1);
        return true;
    }
}
