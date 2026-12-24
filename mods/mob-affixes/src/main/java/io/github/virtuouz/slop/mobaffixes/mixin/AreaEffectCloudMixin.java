package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import java.util.List;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The cloud of a lingering potion reaches a mob at any part of its body, once. */
@Mixin(AreaEffectCloud.class)
abstract class AreaEffectCloudMixin {
    @ModifyExpressionValue(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> slop_mob_affixes$parts(List<LivingEntity> found) {
        AreaEffectCloud cloud = (AreaEffectCloud) (Object) this;
        return Bodies.withOwners(LivingEntity.class, cloud.level(), cloud.getBoundingBox(), found);
    }

    // The cloud measures how far a mob is across the ground.
    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getX()D"))
    private double slop_mob_affixes$partX(LivingEntity mob, Operation<Double> original) {
        Entity near = Bodies.nearest((AreaEffectCloud) (Object) this, mob);
        return near == mob ? original.call(mob) : near.getX();
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getZ()D"))
    private double slop_mob_affixes$partZ(LivingEntity mob, Operation<Double> original) {
        Entity near = Bodies.nearest((AreaEffectCloud) (Object) this, mob);
        return near == mob ? original.call(mob) : near.getZ();
    }
}
