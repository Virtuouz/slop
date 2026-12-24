package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
    @Shadow private IntOpenHashSet piercingIgnoreEntityIds;

    /** A piercing arrow that went through a boss goes through its parts as well. */
    @ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
    private boolean slop_mob_affixes$piercedOnce(boolean can, Entity target) {
        Mob mob = Bodies.owner(target);
        return can
                && (mob == null
                        || piercingIgnoreEntityIds == null
                        || !piercingIgnoreEntityIds.contains(mob.getId()));
    }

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
