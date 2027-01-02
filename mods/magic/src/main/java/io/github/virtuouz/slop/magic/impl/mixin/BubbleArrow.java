package io.github.virtuouz.slop.magic.impl.mixin;

import io.github.virtuouz.slop.magic.impl.cast.Casting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
abstract class BubbleArrow {
    // Avoid the vanilla failed-damage bounce overwriting the outward impulse.
    @Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
    private void intercept(HitResult hit, CallbackInfoReturnable<ProjectileDeflection> ci) {
        if ((Object) this instanceof AbstractArrow arrow
                && hit instanceof EntityHitResult entity
                && entity.getEntity() instanceof ServerPlayer player
                && Casting.reflect(player, arrow)) ci.setReturnValue(ProjectileDeflection.REVERSE);
    }

    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void harmless(CallbackInfoReturnable<Boolean> ci) {
        if (((Projectile) (Object) this).getTags().contains("slop_magic.repelled"))
            ci.setReturnValue(false);
    }

    @Inject(method = "getOwner", at = @At("HEAD"), cancellable = true)
    private void noCredit(CallbackInfoReturnable<net.minecraft.world.entity.Entity> ci) {
        if (((Projectile) (Object) this).getTags().contains("slop_magic.repelled"))
            ci.setReturnValue(null);
    }
}
