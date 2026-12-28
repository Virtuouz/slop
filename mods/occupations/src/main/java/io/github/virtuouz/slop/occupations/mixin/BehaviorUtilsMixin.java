package io.github.virtuouz.slop.occupations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.occupations.skill.Ranged;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Everything in a brain that walks up to a target or shoots at it asks here how far is enough. */
@Mixin(BehaviorUtils.class)
abstract class BehaviorUtilsMixin {
    @ModifyExpressionValue(
            method = "isWithinAttackRange",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ProjectileWeaponItem;getDefaultProjectileRange()I"))
    private static int slop_occupations$reach(int usual, @Local(argsOnly = true) Mob mob) {
        return Ranged.reach(mob, usual);
    }
}
