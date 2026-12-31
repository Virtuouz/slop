package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProjectileUtil.class)
abstract class HurtProjectileMixin {
    /** Let vanilla compare this body's first clipped part with every other candidate. */
    @WrapOperation(
            method =
                    "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private static AABB slop_combat$first(
            Entity target,
            Operation<AABB> original,
            Level level,
            Entity shot,
            Vec3 from,
            Vec3 to,
            AABB bounds,
            Predicate<Entity> filter,
            float margin) {
        if (shot instanceof Projectile) {
            var parts = Recovery.drawn(target);
            if (!parts.isEmpty()) return Recovery.first(parts, from, to, margin);
        }
        return original.call(target);
    }
}
