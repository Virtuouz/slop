package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.camera.CombatCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseTurnMixin {
    @Unique private float slop_combat$yaw;
    @Unique private float slop_combat$pitch;

    @Inject(
            method = "turnPlayer",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void slop_combat$before(double time, CallbackInfo info) {
        LocalPlayer player = Minecraft.getInstance().player;
        slop_combat$yaw = player.getYRot();
        slop_combat$pitch = player.getXRot();
    }

    @Inject(
            method = "turnPlayer",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V",
                            shift = At.Shift.AFTER))
    private void slop_combat$after(double time, CallbackInfo info) {
        LocalPlayer player = Minecraft.getInstance().player;
        CombatCamera.mouse(
                player.getYRot() - slop_combat$yaw, player.getXRot() - slop_combat$pitch);
    }
}
