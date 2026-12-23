package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SwellGoal.class)
abstract class SwellGoalMixin {
    @Shadow @Final private Creeper creeper;

    /** A titled creeper decides for itself when to blow up, and has to come closer to hit. */
    @ModifyReturnValue(method = "canUse", at = @At("RETURN"))
    private boolean slop_mob_affixes$leaveItToItsMoves(boolean swells) {
        return swells && !Behaviors.hasOwnMoves(creeper);
    }
}
