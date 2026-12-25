package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A cape hangs from the chest, wherever the pose has it. */
@Mixin(CapeLayer.class)
abstract class CapeLayerMixin {
    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At("HEAD"))
    private void slop_combat$follow(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            AbstractClientPlayer wearer,
            float walkPosition,
            float walkSpeed,
            float partialTick,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo info) {
        poseStack.pushPose();
        ThirdPerson.followChest(wearer, poseStack, true);
    }

    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At("RETURN"))
    private void slop_combat$followed(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            AbstractClientPlayer wearer,
            float walkPosition,
            float walkSpeed,
            float partialTick,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo info) {
        poseStack.popPose();
    }
}
