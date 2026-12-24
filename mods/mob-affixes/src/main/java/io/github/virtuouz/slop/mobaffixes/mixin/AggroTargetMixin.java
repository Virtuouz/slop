package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Picks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Every change of target goes through here. An enderman sets its looks and speed by what it is
 * given before it passes it on, so it is asked too.
 */
@Mixin({Mob.class, EnderMan.class})
abstract class AggroTargetMixin {
    @ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
    private LivingEntity slop_mob_affixes$decideTarget(LivingEntity target) {
        Mob mob = (Mob) (Object) this;
        // A guard's king or fellow guard is put right first, so that whoever draws it off with
        // damage keeps it. Two mixins would leave the order to chance.
        return Aggro.decide(mob, Picks.kept(mob, Behaviors.allowedTarget(mob, target)));
    }
}
