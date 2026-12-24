package io.github.virtuouz.slop.bosses.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownPotion.class)
abstract class ThrownPotionMixin {
    /** A splash weakens with the distance to the nearest part, not only to the boss's feet. */
    @WrapOperation(
            method = "applySplash",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/ThrownPotion;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double slop_bosses$nearestPart(
            ThrownPotion potion, Entity target, Operation<Double> original) {
        double nearest = original.call(potion, target);
        if (target instanceof Boss boss) {
            for (BossPart part : boss.parts()) {
                nearest = Math.min(nearest, potion.distanceToSqr(part.position()));
            }
        }
        return nearest;
    }
}
