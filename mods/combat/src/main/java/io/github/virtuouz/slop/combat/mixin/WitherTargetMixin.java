package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Wither's side heads also choose independently of its mob target. */
@Mixin(TargetingConditions.class)
abstract class WitherTargetMixin {
    @ModifyReturnValue(method = "test", at = @At("RETURN"))
    private boolean slop_combat$target(
            boolean allowed, LivingEntity attacker, LivingEntity victim) {
        return allowed && (!(attacker instanceof WitherBoss) || BossBlows.mayTarget(victim));
    }
}
