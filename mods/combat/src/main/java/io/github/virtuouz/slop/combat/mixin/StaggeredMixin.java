package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A mob whose stagger bar stopped it: it can't act, and takes more. One that a heavy blow
 * interrupted only can't act for a moment. Nothing is set on the mob, so nothing is saved with it.
 */
@Mixin(LivingEntity.class)
public abstract class StaggeredMixin {
    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void slop_combat$eject(CallbackInfo info) {
        if (!((Object) this instanceof Mob mob) || mob.level().isClientSide) return;
        BodyPose.fall(mob);
        boolean wait = BodyPose.retain(mob);
        if (mob.deathTime < 19 || !BodyPose.shared(mob) && !wait) return;
        // Leave vanilla's death events, drops and XP alone. Skip only the final smoke event.
        mob.deathTime++;
        if (!wait && !mob.isRemoved())
            mob.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        info.cancel();
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void slop_combat$pin(net.minecraft.world.phys.Vec3 velocity, CallbackInfo info) {
        if ((Object) this instanceof net.minecraft.world.entity.Mob mob
                && io.github.virtuouz.slop.combat.impl.weapon.WeaponSession.nailed(mob)) {
            mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            info.cancel();
        }
    }

    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void slop_combat$lying(Pose pose, CallbackInfoReturnable<EntityDimensions> info) {
        if (Knockdown.low((LivingEntity) (Object) this)) {
            var box = info.getReturnValue();
            info.setReturnValue(
                    EntityDimensions.scalable(box.width(), Math.min(.6F, box.height() * .45F)));
        }
    }

    @Inject(
            method = {"jumpFromGround", "startUsingItem"},
            at = @At("HEAD"),
            cancellable = true)
    private void slop_combat$stay(CallbackInfo info) {
        if (Knockdown.active((LivingEntity) (Object) this)) info.cancel();
    }

    // Asked here, as some mobs answer the question themselves.
    @ModifyExpressionValue(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;isImmobile()Z"))
    private boolean slop_combat$stunned(boolean immobile) {
        return immobile
                || Knockdown.active((LivingEntity) (Object) this)
                || StaggerBars.stunned((LivingEntity) (Object) this)
                || StaggerBars.interrupted((LivingEntity) (Object) this);
    }

    @ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
    private float slop_combat$exposed(float amount, DamageSource source) {
        if (StaggerBars.open((LivingEntity) (Object) this)) {
            double factor =
                    source.getDirectEntity() instanceof ServerPlayer player
                            ? ShieldRules.partner(player)
                                    .map(partner -> partner.punish().damage())
                                    .orElse(1.5)
                            : 1.5;
            return (float) (amount * factor);
        }
        return StaggerBars.stunned((LivingEntity) (Object) this)
                ? (float) (amount * CombatConfig.get().stagger().stunDamage())
                : amount;
    }
}
