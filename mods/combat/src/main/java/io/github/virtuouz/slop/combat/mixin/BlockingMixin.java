package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.ShieldCover;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where vanilla keeps its shields, see {@link Blocks}. */
@Mixin(LivingEntity.class)
abstract class BlockingMixin {
    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;isDamageSourceBlocked(Lnet/minecraft/world/damagesource/DamageSource;)Z"))
    private boolean slop_combat$block(
            LivingEntity self,
            DamageSource source,
            Operation<Boolean> original,
            @Local(argsOnly = true) LocalFloatRef amount,
            @Share("caught") LocalBooleanRef caught,
            @Share("partial") LocalBooleanRef partial) {
        boolean shield = original.call(self, source);
        if (!(self instanceof ServerPlayer player)) {
            return shield;
        }
        if (Blocks.wall(player) && ShieldCover.leaks(source)) shield = false;
        if (!shield) {
            float reduced = ShieldCover.protect(player, source, amount.get());
            if (reduced == 0 && amount.get() > 0) {
                caught.set(true);
                amount.set(0);
                return true;
            }
            amount.set(reduced);
        }
        boolean stopped =
                Blocks.hit(
                        player,
                        source,
                        shield,
                        new Blocks.Amount() {
                            @Override
                            public float get() {
                                return amount.get();
                            }

                            @Override
                            public void set(float value) {
                                partial.set(value < amount.get());
                                amount.set(value);
                            }
                        });
        caught.set(stopped);
        return stopped;
    }

    /** Replace the two vanilla impulses only for the catch. Wear has already run. */
    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;blockUsingShield(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void slop_combat$catch(
            LivingEntity self,
            LivingEntity attacker,
            Operation<Void> original,
            @Share("caught") LocalBooleanRef caught) {
        if (!caught.get()) original.call(self, attacker);
        else if (self instanceof ServerPlayer player
                && player.isUsingItem()
                && attacker.canDisableShield()) player.disableShield();
    }

    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void slop_combat$brace(
            LivingEntity self,
            double strength,
            double x,
            double z,
            Operation<Void> original,
            @Share("caught") LocalBooleanRef caught,
            @Share("partial") LocalBooleanRef partial) {
        if (caught.get()) return;
        boolean planted =
                self instanceof ServerPlayer player
                        && player.onGround()
                        && player.getDeltaMovement().y <= 0
                        && ShieldRules.equipped(player);
        original.call(self, partial.get() ? strength * 0.4 : strength, x, z);
        // Keep the recoil along the floor. Never cancel a jump already in progress.
        if (planted && self.getDeltaMovement().y > 0)
            self.setDeltaMovement(self.getDeltaMovement().multiply(1, 0, 1));
    }

    /** Sync chip damage before LocalPlayer.hurtTo would start a second hurt flash. */
    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;broadcastDamageEvent(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void slop_combat$chip(
            Level level,
            net.minecraft.world.entity.Entity victim,
            DamageSource source,
            Operation<Void> original,
            @Share("partial") LocalBooleanRef partial) {
        if (partial.get() && victim instanceof ServerPlayer player && player.isAlive()) {
            var health =
                    SynchedEntityData.DataValue.create(
                            LivingEntityAccessor.slop_combat$health(), player.getHealth());
            player.connection.send(
                    new ClientboundSetEntityDataPacket(player.getId(), List.of(health)));
        } else original.call(level, victim, source);
    }

    @WrapOperation(
            method = "hurt",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;indicateDamage(DD)V"))
    private void slop_combat$flinch(
            LivingEntity self,
            double x,
            double z,
            Operation<Void> original,
            @Share("partial") LocalBooleanRef partial) {
        if (!partial.get() || !self.isAlive()) original.call(self, x, z);
    }

    @Inject(method = "isBlocking", at = @At("HEAD"), cancellable = true)
    private void slop_combat$release(CallbackInfoReturnable<Boolean> info) {
        if ((Object) this instanceof ServerPlayer player && Engine.replying(player))
            info.setReturnValue(false);
    }

    /** A player's shield blocks as soon as it is up, so that a perfect block can be. */
    @ModifyConstant(method = "isBlocking", constant = @Constant(intValue = 5))
    private int slop_combat$noShieldDelay(int delay) {
        return (Object) this instanceof Player ? 0 : delay;
    }

    @Inject(method = "startUsingItem", at = @At("HEAD"))
    private void slop_combat$shieldUp(InteractionHand hand, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player && !player.isUsingItem()) {
            ItemStack stack = player.getItemInHand(hand);
            if (Blocks.isShield(stack)) {
                Blocks.lower(player);
                Blocks.raised(player);
            }
        }
    }

    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    private void slop_combat$shieldDown(CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player
                && player.isUsingItem()
                && Blocks.isShield(player.getUseItem())) {
            Blocks.lowered(player);
        }
    }
}
