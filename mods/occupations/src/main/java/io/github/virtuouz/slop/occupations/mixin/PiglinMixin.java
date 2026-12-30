package io.github.virtuouz.slop.occupations.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.virtuouz.slop.occupations.impl.Occupied;
import io.github.virtuouz.slop.occupations.skill.Alarm;
import io.github.virtuouz.slop.occupations.skill.Skill;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Piglins like crossbows and gold so much that a guard would soon stand there without a sword. */
@Mixin(Piglin.class)
abstract class PiglinMixin {
    @ModifyReturnValue(method = "removeWhenFarAway", at = @At("RETURN"))
    private boolean slop_occupations$onDuty(boolean may) {
        return may && !Occupied.hasSkill((Mob) (Object) this, Skill.Type.DUTY);
    }

    // Keep conversion ticking, but do not let the brain attack or replace the route.
    @WrapWithCondition(
            method = "customServerAiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/ai/Brain;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private boolean slop_occupations$watch(Brain<?> brain, ServerLevel level, LivingEntity owner) {
        return !Alarm.watching((Mob) owner);
    }

    // A suspended brain cannot finish a barter. Leave the gold with its owner.
    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void slop_occupations$noBarter(
            Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        if (Alarm.watching((Mob) (Object) this)
                && player.getItemInHand(hand).is(PiglinAi.BARTERING_ITEM)) {
            result.setReturnValue(InteractionResult.PASS);
        }
    }

    @ModifyReturnValue(method = "wantsToPickUp", at = @At("RETURN"))
    private boolean slop_occupations$leaveLoot(boolean wants) {
        return wants && !Alarm.watching((Mob) (Object) this);
    }

    @ModifyReturnValue(
            method =
                    "canReplaceCurrentItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"))
    private boolean slop_occupations$keepWeapon(boolean may, ItemStack found, ItemStack current) {
        return may && !Occupied.wouldGiveUpWeapon((Mob) (Object) this, found, current);
    }
}
