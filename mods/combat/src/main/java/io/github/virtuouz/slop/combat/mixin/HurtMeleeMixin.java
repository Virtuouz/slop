package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
abstract class HurtMeleeMixin {
    @WrapOperation(
            method = "isWithinMeleeAttackRange",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/phys/AABB;intersects(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean slop_combat$reach(
            AABB attack, AABB target, Operation<Boolean> original, LivingEntity victim) {
        var parts = Recovery.drawn(victim);
        if (parts.isEmpty()) return original.call(attack, target);
        return parts.stream().anyMatch(part -> original.call(attack, part));
    }
}
