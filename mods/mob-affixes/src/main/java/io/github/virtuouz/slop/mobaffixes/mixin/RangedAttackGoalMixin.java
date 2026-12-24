package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.PotionThrows;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RangedAttackGoal.class)
abstract class RangedAttackGoalMixin {
    @Shadow @Final private Mob mob;
    @Shadow private LivingEntity target;
    @Shadow private int attackTime;

    /** Lets a witch's look begin its throw before the potion is there. */
    @Inject(method = "tick", at = @At("TAIL"))
    private void slop_mob_affixes$windUp(CallbackInfo info) {
        PotionThrows.coming(mob, target, attackTime);
    }
}
