package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MeleeAttackGoal.class)
abstract class MeleeAttackGoalMixin {
    @Shadow @Final protected PathfinderMob mob;

    /** A titled miniboss still walks up to its target, but hits with its own moves. */
    @Inject(method = "checkAndPerformAttack", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$useOwnMoves(LivingEntity target, CallbackInfo info) {
        if (Behaviors.hasOwnMoves(mob)) {
            info.cancel();
        }
    }
}
