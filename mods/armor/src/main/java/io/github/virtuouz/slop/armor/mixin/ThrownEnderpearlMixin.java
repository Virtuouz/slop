package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.armor.impl.shell.Lining;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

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
}
