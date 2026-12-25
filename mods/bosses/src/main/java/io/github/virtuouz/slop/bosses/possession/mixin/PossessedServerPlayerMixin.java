package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class PossessedServerPlayerMixin {
    private ServerPlayer slop_bosses$self() {
        return (ServerPlayer) (Object) this;
    }

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$refused(DamageSource source, CallbackInfoReturnable<Boolean> info) {
        if (Possessions.refuses(slop_bosses$self(), source)) {
            info.setReturnValue(true);
        }
    }

    /** Killing a held body is allowed also where players can't hurt each other. */
    @Inject(method = "canHarmPlayer", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$harm(Player attacker, CallbackInfoReturnable<Boolean> info) {
        if (Possessions.forwarding(slop_bosses$self())) {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "setCamera", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$camera(Entity camera, CallbackInfo info) {
        if (Possessions.keepsCamera(slop_bosses$self())) {
            info.cancel();
        }
    }

    @Inject(method = "changeDimension", at = @At("HEAD"))
    private void slop_bosses$leaves(
            DimensionTransition transition, CallbackInfoReturnable<Entity> info) {
        ServerPlayer player = slop_bosses$self();
        if (transition.newLevel() != player.serverLevel()) {
            Possessions.release(player);
        }
    }

    /** After the message and the drops. */
    @Inject(method = "die", at = @At("TAIL"))
    private void slop_bosses$died(DamageSource source, CallbackInfo info) {
        Possessions.release(slop_bosses$self());
    }
}
