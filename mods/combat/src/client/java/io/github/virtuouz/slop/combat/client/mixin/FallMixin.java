package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.combat.client.effect.Pain;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nobody falls dead, which also turns them red, before the blade arrives. */
@Mixin(LivingEntity.class)
abstract class FallMixin {
    @ModifyExpressionValue(
            method = "baseTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;shouldTickDeath(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean slop_combat$stand(boolean falls) {
        return falls && !Pain.waits((LivingEntity) (Object) this);
    }
}
