package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.monster.SpellcasterIllager$SpellcasterUseSpellGoal")
abstract class SpellGoalMixin {
    /** A titled evoker casts its own moves instead. */
    @WrapOperation(
            method = "canUse",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/SpellcasterIllager;isCastingSpell()Z"))
    private boolean slop_mob_affixes$useOwnMoves(
            SpellcasterIllager caster, Operation<Boolean> casting) {
        return casting.call(caster) || Behaviors.hasOwnMoves(caster);
    }
}
