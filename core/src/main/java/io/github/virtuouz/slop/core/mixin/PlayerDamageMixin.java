package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.trait.Traits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Where a player loses health, after armor, resistance and absorption: what a gem holds back is
 * then exactly what would have been lost.
 */
@Mixin(Player.class)
public abstract class PlayerDamageMixin {
    /** Before armor, as all other damage. */
    @ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
    private float slopCore$traits(float amount, @Local(argsOnly = true) DamageSource source) {
        return (Object) this instanceof ServerPlayer player
                ? Traits.taken(player, source, amount)
                : amount;
    }

    @WrapOperation(
            method = "actuallyHurt",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void slopCore$hold(
            Player player,
            float health,
            Operation<Void> original,
            @Local(argsOnly = true) DamageSource source) {
        if (player instanceof ServerPlayer server) {
            float amount = server.getHealth() - health;
            float now = ActiveGems.damaged(server, source, amount);
            if (now != amount) {
                health = server.getHealth() - now;
            }
        }
        original.call(player, health);
    }
}
