package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.BoneShards;
import io.github.virtuouz.slop.mobaffixes.behavior.ThrowShardGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSkeleton.class)
abstract class AbstractSkeletonMixin {
    @Shadow @Final private RangedBowAttackGoal<AbstractSkeleton> bowGoal;
    @Shadow @Final private MeleeAttackGoal meleeGoal;
    @Unique private ThrowShardGoal slop_mob_affixes$throwGoal;

    /**
     * One that throws bone shards and holds nothing does that instead of walking up to hit. With
     * something else in its hand it fights as any skeleton does.
     */
    @Inject(method = "reassessWeaponGoal", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$throwWithoutABow(CallbackInfo info) {
        AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
        if (skeleton.level() == null || skeleton.level().isClientSide) {
            return;
        }
        GoalSelector goals = ((MobGoalsAccessor) skeleton).slop_mob_affixes$goals();
        if (BoneShards.throwsShards(skeleton) && skeleton.getMainHandItem().isEmpty()) {
            goals.removeGoal(meleeGoal);
            goals.removeGoal(bowGoal);
            if (slop_mob_affixes$throwGoal == null) {
                slop_mob_affixes$throwGoal = new ThrowShardGoal(skeleton);
                goals.addGoal(4, slop_mob_affixes$throwGoal);
            }
            info.cancel();
        } else if (slop_mob_affixes$throwGoal != null) {
            goals.removeGoal(slop_mob_affixes$throwGoal);
            slop_mob_affixes$throwGoal = null;
        }
    }
}
