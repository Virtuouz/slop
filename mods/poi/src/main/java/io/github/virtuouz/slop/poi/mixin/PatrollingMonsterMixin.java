package io.github.virtuouz.slop.poi.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every monster but the pillager comes out of a trial spawner in a lit room. With one of them up
 * next the spawner would wait for the dark for ever, and the trial would never end.
 */
@Mixin(PatrollingMonster.class)
abstract class PatrollingMonsterMixin {
    @Inject(method = "checkPatrollingMonsterSpawnRules", at = @At("HEAD"), cancellable = true)
    private static void slopPoi$trialsIgnoreLight(
            EntityType<? extends PatrollingMonster> type,
            LevelAccessor level,
            MobSpawnType reason,
            BlockPos pos,
            RandomSource random,
            CallbackInfoReturnable<Boolean> allowed) {
        if (MobSpawnType.ignoresLightRequirements(reason)) {
            allowed.setReturnValue(
                    Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random));
        }
    }
}
