package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Warden.class)
abstract class WardenTargetMixin {
    @ModifyReturnValue(method = "canTargetEntity", at = @At("RETURN"))
    private boolean slop_combat$target(boolean allowed, Entity entity) {
        return allowed && (!(entity instanceof LivingEntity living) || BossBlows.mayTarget(living));
    }
}
