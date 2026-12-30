package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
            @Share("perfect") LocalBooleanRef perfect) {
        boolean shield = original.call(self, source);
        if (!(self instanceof ServerPlayer player)) {
            return shield;
        }
        return Blocks.hit(
                player,
                source,
                shield,
                new Blocks.Amount() {
                    @Override
                    public void perfect() {
                        perfect.set(true);
                    }

                    @Override
                    public float get() {
                        return amount.get();
                    }

                    @Override
                    public void set(float value) {
                        amount.set(value);
                    }
                });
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
            @Share("perfect") LocalBooleanRef perfect) {
        if (!perfect.get()) original.call(self, attacker);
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
            @Share("perfect") LocalBooleanRef perfect) {
        if (!perfect.get()) original.call(self, strength, x, z);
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
