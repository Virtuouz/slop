package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla lifts everything it knocks back. What only sways from a hit slides instead. */
@Mixin(LivingEntity.class)
abstract class FootingMixin {
    @WrapOperation(
            method = "knockback",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private void slop_combat$keepFooting(
            LivingEntity self, double x, double y, double z, Operation<Void> set) {
        Vec3 motion = PlayerStrikes.push(self, Swings.push(self, new Vec3(x, y, z)));
        set.call(self, motion.x, motion.y, motion.z);
    }
}
