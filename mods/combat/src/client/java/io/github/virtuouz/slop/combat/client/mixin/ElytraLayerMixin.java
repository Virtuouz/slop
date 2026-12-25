package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wings hang from the chest, wherever the pose has it. */
@Mixin(ElytraLayer.class)
abstract class ElytraLayerMixin {
    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"))
    private void slop_combat$follow(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            LivingEntity wearer,
            float walkPosition,
            float walkSpeed,
            float partialTick,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo info) {
        poseStack.pushPose();
        ThirdPerson.followChest(wearer, poseStack, false);
    }

    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("RETURN"))
    private void slop_combat$followed(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            LivingEntity wearer,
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
