package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.Deflection;
import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
abstract class RollArrowMixin implements Deflection.Flight {
    @Unique private Vec3 slop_combat$returnVelocity;

    @Override
    public void slop_combat$redirect(ServerPlayer player) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        slop_combat$returnVelocity = player.getLookAngle().scale(arrow.getDeltaMovement().length());
        arrow.setOwner(player);
    }

    @Inject(method = "onHitEntity", at = @At("RETURN"))
    private void slop_combat$return(EntityHitResult hit, CallbackInfo info) {
        if (slop_combat$returnVelocity == null) return;
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        arrow.setDeltaMovement(slop_combat$returnVelocity);
        arrow.hurtMarked = true;
        slop_combat$returnVelocity = null;
    }

    @WrapOperation(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/AbstractArrow;findHitEntity(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/EntityHitResult;"))
    private EntityHitResult slop_combat$arrow(
            AbstractArrow arrow, Vec3 from, Vec3 to, Operation<EntityHitResult> sweep) {
        return ((EvadeGrant.Flight) arrow).slop_combat$trace(() -> sweep.call(arrow, from, to));
    }
}
