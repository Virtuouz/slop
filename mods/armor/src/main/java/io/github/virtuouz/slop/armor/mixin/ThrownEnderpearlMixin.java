package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.armor.impl.shell.Lining;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import io.github.virtuouz.slop.armor.impl.trim.LittleDoom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pearls that don't hurt whoever threw them, and sometimes come back. */
@Mixin(ThrownEnderpearl.class)
public abstract class ThrownEnderpearlMixin {
    @WrapOperation(
            method = "onHit",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean slopArmor$land(
            Entity entity, DamageSource source, float amount, Operation<Boolean> hurt) {
        if (entity instanceof ServerPlayer player
                && Linings.amount(player, Lining.Does.SPARE_PEARLS) > 0) {
            Linings.spare(
                    player,
                    Lining.Does.SPARE_PEARLS,
                    ((ThrownEnderpearl) (Object) this).getItem().copyWithCount(1));
            return false;
        }
        return hurt.call(entity, source, amount);
    }

    /**
     * Its thrower has gone through it, and it is about to vanish. The first of the two calls is for
     * throwers that may not.
     */
    @Inject(
            method = "onHit",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/ThrownEnderpearl;discard()V",
                            ordinal = 1))
    private void slopArmor$landed(HitResult hit, CallbackInfo info) {
        ThrownEnderpearl pearl = (ThrownEnderpearl) (Object) this;
        if (pearl.getOwner() instanceof ServerPlayer player
                && pearl.level() instanceof ServerLevel level) {
            LittleDoom.land(player, level, pearl.position());
        }
    }
}
