package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.testbed.Duel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerPoses.class, remap = false)
abstract class DuelPoseMixin {
    @Inject(method = "seen", at = @At("HEAD"))
    private static void shield(Minecraft client, ActionMessage message, CallbackInfo info) {
        if (message.kind() == ActionMessage.SHIELD_PERFECT)
            Duel.event("shield_flash", message.entity());
    }

    @Inject(
            method =
                    "swing(Lnet/minecraft/world/entity/player/Player;Lio/github/virtuouz/slop/combat/client/pose/PlayerPoses$Swing;Lio/github/virtuouz/slop/combat/client/pose/PlayerPoses$Swing;Z)V",
            at = @At("HEAD"))
    private static void swing(
            Player player,
            PlayerPoses.Swing swing,
            PlayerPoses.Swing after,
            boolean two,
            CallbackInfo info) {
        Duel.event("swing", player.getId() + "/" + swing.step());
    }

    @Inject(method = "roll", at = @At("HEAD"))
    private static void roll(Player player, double x, double z, double length, CallbackInfo info) {
        io.github.virtuouz.slop.testbed.DuelClient.rolled();
        Duel.event("roll", player.getId() + "/" + length);
    }

    @Inject(method = "stopRoll", at = @At("HEAD"))
    private static void stop(Player player, CallbackInfo info) {
        io.github.virtuouz.slop.testbed.DuelClient.cancel();
        Duel.event("cancel", player.getId());
    }

    @Inject(method = "guard", at = @At("HEAD"))
    private static void guard(
            Player player, PlayerPoses.Guarding guard, boolean two, CallbackInfo info) {
        Duel.event(guard.name().toLowerCase(java.util.Locale.ROOT), player.getId());
    }
}
