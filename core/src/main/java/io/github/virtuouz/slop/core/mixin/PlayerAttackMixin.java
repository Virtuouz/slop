package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.gear.EffectHooks;
import io.github.virtuouz.slop.core.impl.trait.Traits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A hit without the combat engine: it counts if the swing was fully ready. */
@Mixin(Player.class)
public abstract class PlayerAttackMixin {
    // Before the attack resets it.
    @Inject(method = "attack", at = @At("HEAD"))
    private void slopCore$strength(
            Entity target, CallbackInfo callback, @Share("strength") LocalFloatRef strength) {
        strength.set(((Player) (Object) this).getAttackStrengthScale(0.5F));
        if ((Object) this instanceof ServerPlayer player) {
            ActiveGems.attacked(player);
        }
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean slopCore$hit(
            Entity target,
            DamageSource source,
            float amount,
            Operation<Boolean> original,
            @Share("strength") LocalFloatRef strength) {
        LivingEntity living = EffectHooks.living(target);
        float before = living == null ? 0 : living.getHealth() + living.getAbsorptionAmount();
        boolean hurt =
                living != null && (Object) this instanceof ServerPlayer player
                        ? Traits.attack(
                                player, amount, damage -> original.call(target, source, damage))
                        : original.call(target, source, amount);
        if (hurt && living != null && (Object) this instanceof ServerPlayer player) {
            float dealt = before - living.getHealth() - living.getAbsorptionAmount();
            // Gems first: the hit counts for them even if an effect then kills.
            ActiveGems.vanillaHit(player, living, strength.get(), dealt);
            EffectHooks.vanillaHit(player, living, strength.get(), dealt);
            if (dealt > 0 && strength.get() > EffectHooks.FULL_SWING) {
                Traits.vanillaHit(player, living, dealt);
            }
        }
        return hurt;
    }
}
