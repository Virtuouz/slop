package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells force fields that a pearl moved its thrower. */
@Mixin(ThrownEnderpearl.class)
abstract class ForceFieldPearlMixin {
    @Inject(
            method = "onHit",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetCurrentImpulseContext()V"))
    private void slop_bosses$pearl(HitResult hit, CallbackInfo info) {
        if (((ThrownEnderpearl) (Object) this).getOwner() instanceof ServerPlayer player) {
            ForceFields.pearl(player);
        }
    }
}
