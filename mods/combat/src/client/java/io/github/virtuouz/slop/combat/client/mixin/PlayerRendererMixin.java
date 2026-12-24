package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {
    @Inject(
            method =
                    "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("TAIL"))
    private void slop_combat$tumble(
            AbstractClientPlayer player,
            PoseStack poseStack,
            float bob,
            float bodyYaw,
            float partialTick,
            float scale,
            CallbackInfo info) {
        ThirdPerson.tumble(player, poseStack, bodyYaw, partialTick);
    }

    @Inject(method = "renderHand", at = @At("HEAD"))
    private void slop_combat$bareArm(CallbackInfo info) {
        ThirdPerson.handOnly(true);
    }

    @Inject(method = "renderHand", at = @At("RETURN"))
    private void slop_combat$bareArmDone(CallbackInfo info) {
        ThirdPerson.handOnly(false);
    }
}
