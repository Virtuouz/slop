package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.impl.Swings;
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

/** Changes vanilla's attack only while the engine's hit runs, see {@link Swings#blow}. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void slop_combat$onlyOnceASwing(Entity target, CallbackInfo info) {
        Swings.Blow blow = Swings.blow((Entity) (Object) this);
        if (blow != null && !blow.firstAttack(target)) {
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
        Swings.Blow blow = Swings.blow((Entity) (Object) this);
        return blow == null
                ? original.call(target, source, amount)
                : blow.damage(target, amount, damage -> original.call(target, source, damage));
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
        if (blow == null) {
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
        return Swings.blow((Entity) (Object) this) == null && original.call(item);
    }
}
