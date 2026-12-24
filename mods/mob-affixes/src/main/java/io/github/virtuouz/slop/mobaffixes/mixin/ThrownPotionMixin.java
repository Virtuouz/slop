package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownPotion.class)
abstract class ThrownPotionMixin {
    /** A splash at any part of a body reaches the mob, once. */
    @ModifyExpressionValue(
            method = "applySplash",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> slop_mob_affixes$splashParts(List<LivingEntity> found) {
        ThrownPotion potion = (ThrownPotion) (Object) this;
        AABB area = potion.getBoundingBox().inflate(4, 2, 4);
        return Bodies.withOwners(LivingEntity.class, potion.level(), area, found);
    }

    @WrapOperation(
            method = "applySplash",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/ThrownPotion;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double slop_mob_affixes$nearestPart(
            ThrownPotion potion, Entity target, Operation<Double> original) {
        return Bodies.distanceSqr(potion, target, original.call(potion, target));
    }

    /** Water has no effect on a creeper, but it keeps a burnt out one cold. */
    @Inject(method = "applyWater", at = @At("TAIL"))
    private void slop_mob_affixes$splashWater(CallbackInfo info) {
        Behaviors.waterSplash((ThrownPotion) (Object) this);
    }

    /** Nothing says whom a potion reached, so this asks by the game's own rule. */
    @Inject(method = "applySplash", at = @At("TAIL"))
    private void slop_mob_affixes$tellThrower(CallbackInfo info) {
        ThrownPotion potion = (ThrownPotion) (Object) this;
        if (potion.getOwner() instanceof Mob thrower) {
            for (LivingEntity victim :
                    potion.level()
                            .getEntitiesOfClass(
                                    LivingEntity.class,
                                    potion.getBoundingBox().inflate(4, 2, 4),
                                    other ->
                                            other != thrower
                                                    && other.isAffectedByPotions()
                                                    && potion.distanceToSqr(other) < 16)) {
                Behaviors.splashed(thrower, victim);
            }
        }
    }
}
