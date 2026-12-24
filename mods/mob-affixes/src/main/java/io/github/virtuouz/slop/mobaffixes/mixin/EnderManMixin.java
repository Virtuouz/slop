package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * An enderman dodges projectiles and thrown potions instead of being hurt by them. The boss that
 * can't see is hurt like any other mob.
 */
@Mixin(EnderMan.class)
abstract class EnderManMixin {
    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/damagesource/DamageSource;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean slop_mob_affixes$shootable(
            DamageSource source, TagKey<?> tag, Operation<Boolean> original) {
        return !Behaviors.isSightless((EnderMan) (Object) this) && original.call(source, tag);
    }

    /** Only its thrown potions are asked about by what hit it. */
    @ModifyExpressionValue(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/damagesource/DamageSource;getDirectEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity slop_mob_affixes$splashable(Entity direct) {
        return Behaviors.isSightless((EnderMan) (Object) this) ? null : direct;
    }
}
