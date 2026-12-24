package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownTrident.class)
abstract class ThrownTridentMixin {
    /** As for arrows: in the boss that can't see, it doesn't fly on as through an enderman. */
    @ModifyExpressionValue(
            method = "onHitEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;getType()Lnet/minecraft/world/entity/EntityType;"))
    private EntityType<?> slop_mob_affixes$bounceOffTheSightless(
            EntityType<?> type, EntityHitResult hit) {
        return Behaviors.isSightless(hit.getEntity()) ? null : type;
    }
}
