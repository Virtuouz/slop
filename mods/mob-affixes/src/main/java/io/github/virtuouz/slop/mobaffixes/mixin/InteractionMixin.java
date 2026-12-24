package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes {@link HitProxy} and the parts of {@link Bodies} stand in for their mob. */
@Mixin(Interaction.class)
abstract class InteractionMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void slop_mob_affixes$goWithItsMob(CallbackInfo info) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide) {
            return;
        }
        if (HitProxy.is(self) && !(self.getVehicle() instanceof Mob mob && mob.isAlive())
                || Bodies.owner(self) != null && !Bodies.holds(self)) {
            self.discard();
        }
    }

    /** Arrows fly through other interaction entities. */
    @ModifyReturnValue(method = "canBeHitByProjectile", at = @At("RETURN"))
    private boolean slop_mob_affixes$partsStopArrows(boolean can) {
        return can || Bodies.owner((Entity) (Object) this) != null;
    }

    @Inject(method = "skipAttackInteraction", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$passOnHits(
            Entity attacker, CallbackInfoReturnable<Boolean> info) {
        Entity self = (Entity) (Object) this;
        Mob mob = Bodies.target(self);
        if (mob != null && attacker instanceof Player player) {
            Bodies.strike(self, () -> player.attack(mob));
            info.setReturnValue(true);
        }
    }

    /**
     * Players' games take a click on an interaction entity as used up, so what it would have done,
     * such as raising a shield, is done here.
     */
    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$passOnClicks(
            Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> info) {
        Entity self = (Entity) (Object) this;
        Mob mob = Bodies.target(self);
        if (mob == null || !(player instanceof ServerPlayer server)) {
            return;
        }
        for (InteractionHand used : InteractionHand.values()) {
            if (player.interactOn(mob, used).consumesAction()) {
                break;
            }
            ItemStack stack = player.getItemInHand(used);
            if (server.gameMode.useItem(server, server.level(), stack, used).consumesAction()) {
                break;
            }
        }
        info.setReturnValue(InteractionResult.CONSUME);
    }
}
