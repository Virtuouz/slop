package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({AbstractSkeleton.class, Witch.class})
abstract class RangedAttackMixin {
    /** A titled miniboss still keeps its distance, but shoots with its own moves. */
    @Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$useOwnMoves(LivingEntity target, float power, CallbackInfo info) {
        if (Behaviors.hasOwnMoves((Mob) (Object) this)) {
            info.cancel();
        }
    }
}
