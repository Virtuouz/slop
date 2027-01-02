package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.hit.Strike;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops attacks while down. Otherwise changes only engine hits from {@link Swings#blow}, or of a
 * move, {@link PlayerStrikes#now}.
 */
@Mixin(Player.class)
abstract class PlayerMixin {
    // Count only health lost after armor, effects and absorption.
    @WrapOperation(
            method = "actuallyHurt",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void slop_combat$healthLost(
            Player body,
            float health,
            Operation<Void> set,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) DamageSource source) {
        float before = body.getHealth();
        if (body instanceof ServerPlayer owner) {
            float loss = before - health;
            float adjusted =
                    io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.held(owner)
                            .incoming(owner, source, loss);
            if (adjusted != loss) health = before - adjusted;
        }
        set.call(body, health);
        if (body instanceof ServerPlayer player) Recovery.hurt(player, before - player.getHealth());
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void slop_combat$onlyOnceASwing(Entity target, CallbackInfo info) {
        if (Knockdown.active((Player) (Object) this)) {
            info.cancel();
            return;
        }
        Swings.Blow blow = Swings.blow((Entity) (Object) this);
        Strike strike = PlayerStrikes.now((Entity) (Object) this);
        if (blow != null && !blow.firstAttack(target)
                || strike != null && !strike.firstAttack(target)) {
            info.cancel();
        }
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean slop_combat$damageOfTheAttack(
            Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        Strike strike = PlayerStrikes.now((Entity) (Object) this);
        if (strike != null) {
            return strike.damage(
                    target, source, amount, damage -> original.call(target, source, damage));
        }
        Swings.Blow blow = Swings.blow((Entity) (Object) this);
        return blow == null
                ? original.call(target, source, amount)
                : blow.damage(
                        target, source, amount, damage -> original.call(target, source, damage));
    }

    /** A swing wears its weapon once, however many it hits, as vanilla's sweep does. */
    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;postHurtEnemy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player;)V"))
    private void slop_combat$wearOnce(
            ItemStack weapon, LivingEntity target, Player attacker, Operation<Void> original) {
        Swings.Blow blow = Swings.blow(attacker);
        Strike strike = PlayerStrikes.now(attacker);
        if (strike != null) {
            strike.wearLater(weapon, target);
        } else if (blow == null) {
            original.call(weapon, target, attacker);
        } else {
            blow.wearLater(weapon, target);
        }
    }

    /**
     * A weapon's perfect block counts as a shield's for the attacker, but an axe then has no shield
     * to disable.
     */
    @WrapOperation(
            method = "blockUsingShield",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Player;disableShield()V"))
    private void slop_combat$onlyARaisedShield(Player player, Operation<Void> original) {
        if (player.isUsingItem()) {
            original.call(player);
        }
    }

    /** No sweep: the attack's shape already takes several enemies. */
    @WrapOperation(method = "attack", constant = @Constant(classValue = SwordItem.class))
    private boolean slop_combat$noSweep(Object item, Operation<Boolean> original) {
        return Swings.blow((Entity) (Object) this) == null
                && PlayerStrikes.now((Entity) (Object) this) == null
                && original.call(item);
    }

    /** Sprinting and the enchantment push as far in several blows as in one swing. */
    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void slop_combat$push(
            LivingEntity target, double strength, double x, double z, Operation<Void> original) {
        Strike strike = PlayerStrikes.now((Entity) (Object) this);
        original.call(target, strike == null ? strength : strength * strike.push(), x, z);
    }

    /** Fire, thorns and the like, once in a whole swing's worth of blows. */
    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void slop_combat$enchant(
            ServerLevel level, Entity target, DamageSource source, Operation<Void> original) {
        Strike strike = PlayerStrikes.now((Entity) (Object) this);
        if (strike == null || strike.enchants(target)) {
            original.call(level, target, source);
        }
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/player/Player;causeFoodExhaustion(F)V"))
    private void slop_combat$tire(Player player, float exhaustion, Operation<Void> original) {
        Strike strike = PlayerStrikes.now(player);
        original.call(
                player, strike == null ? exhaustion : (float) (exhaustion * strike.exhaustion()));
    }
}
