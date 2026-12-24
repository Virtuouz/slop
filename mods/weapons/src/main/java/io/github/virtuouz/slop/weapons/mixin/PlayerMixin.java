package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import io.github.virtuouz.slop.weapons.impl.effect.EffectHooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A hit without the combat engine: it counts if the swing was fully ready. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    // Before the attack resets it.
    @Inject(method = "attack", at = @At("HEAD"))
    private void slopWeapons$strength(
            Entity target, CallbackInfo callback, @Share("strength") LocalFloatRef strength) {
        strength.set(((Player) (Object) this).getAttackStrengthScale(0.5F));
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean slopWeapons$hit(
            Entity target,
            DamageSource source,
            float amount,
            Operation<Boolean> original,
            @Share("strength") LocalFloatRef strength) {
        boolean hurt = original.call(target, source, amount);
        if (hurt && (Object) this instanceof ServerPlayer player) {
            EffectHooks.vanillaHit(player, target, strength.get());
        }
        return hurt;
    }
}
