package io.github.virtuouz.slop.mobaffixes.mixin;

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

/** Makes {@link HitProxy} stand in for the mob it rides. */
@Mixin(Interaction.class)
abstract class InteractionMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void slop_mob_affixes$goWithItsMob(CallbackInfo info) {
        Entity self = (Entity) (Object) this;
        if (HitProxy.is(self)
                && !(self.getVehicle() instanceof Mob mob && mob.isAlive())
                && !self.level().isClientSide) {
            self.discard();
        }
    }

    @Inject(method = "skipAttackInteraction", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$passOnHits(
            Entity attacker, CallbackInfoReturnable<Boolean> info) {
        Entity self = (Entity) (Object) this;
        if (HitProxy.is(self)
                && attacker instanceof Player player
                && self.getVehicle() instanceof Mob mob) {
            player.attack(mob);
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
        if (!HitProxy.is(self)
                || !(player instanceof ServerPlayer server)
                || !(self.getVehicle() instanceof Mob mob)) {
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
