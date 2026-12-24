package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
    /**
     * An arrow that hurt an enderman flies on as if it had missed. In the boss that can't see it
     * stays, so it doesn't bounce about inside.
     */
    @ModifyExpressionValue(
            method = "onHitEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;getType()Lnet/minecraft/world/entity/EntityType;"))
    private EntityType<?> slop_mob_affixes$stickInTheSightless(
            EntityType<?> type, EntityHitResult hit) {
        return Behaviors.isSightless(hit.getEntity()) ? null : type;
    }
}
