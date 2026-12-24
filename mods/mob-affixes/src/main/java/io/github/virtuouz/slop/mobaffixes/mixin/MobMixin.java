package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.behavior.BoneShards;
import io.github.virtuouz.slop.mobaffixes.behavior.Steering;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
abstract class MobMixin {
    /** Daylight would kill undead minibosses before anyone could fight them. */
    @ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
    private boolean slop_mob_affixes$minibossesDontBurn(boolean burns) {
        return burns && !AffixedMobs.get((Mob) (Object) this).tier().isMiniboss();
    }

    /**
     * One that throws bone shards takes nothing into its hands, or a sword or a bit of dirt would
     * stop it throwing, and a bow would be a bow again.
     */
    @ModifyReturnValue(method = "wantsToPickUp", at = @At("RETURN"))
    private boolean slop_mob_affixes$throwersKeepHandsFree(boolean wants, ItemStack stack) {
        Mob mob = (Mob) (Object) this;
        return wants
                && !(BoneShards.throwsShards(mob)
                        && mob.getEquipmentSlotForItem(stack).getType() == EquipmentSlot.Type.HAND);
    }

    /** While it is steered, its goals choose neither where to go nor whom to fight. */
    @WrapOperation(
            method = "serverAiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
    private void slop_mob_affixes$steerGoals(GoalSelector goals, Operation<Void> original) {
        if (!Steering.isHeld((Mob) (Object) this)) {
            original.call(goals);
        }
    }

    @WrapOperation(
            method = "serverAiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
    private void slop_mob_affixes$steerRunningGoals(
            GoalSelector goals, boolean all, Operation<Void> original) {
        if (!Steering.isHeld((Mob) (Object) this)) {
            original.call(goals, all);
        }
    }
}
