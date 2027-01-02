package io.github.virtuouz.slop.testbed.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.testbed.Carry;
import io.github.virtuouz.slop.testbed.ReactionStage;
import io.github.virtuouz.slop.testbed.RopeTrial;
import io.github.virtuouz.slop.testbed.SocketFitting;
import io.github.virtuouz.slop.testbed.StanceRenderer;
import io.github.virtuouz.slop.testbed.Trace;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class TraceBodyMixin {
    @Unique private final Carry slop_testbed$gear = new Carry();

    @Shadow protected EntityModel<?> model;

    @Unique private long slop_testbed$stockStart;

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true)
    private void slop_testbed$dart(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        long began = io.github.virtuouz.slop.testbed.Film.sampleDart() ? System.nanoTime() : 0;
        if (StanceRenderer.render(entity, partial, stack, buffers, light)) {
            if (began != 0) Trace.cost(System.nanoTime() - began);
            info.cancel();
        } else if (began != 0
                && Trace.compareBodies()
                && entity instanceof net.minecraft.world.entity.player.Player) {
            slop_testbed$stockStart = began;
        }
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL"))
    private void slop_testbed$restoreCarry(CallbackInfo info) {
        slop_testbed$gear.restore();
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                            shift = At.Shift.AFTER))
    private void slop_testbed$carry(
            LivingEntity entity,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        slop_testbed$gear.render(entity, model, poseStack, buffers, light, partialTick);
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private void slop_testbed$fitting(
            LivingEntity entity,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        // Switching textures later would close the buffer reserved for the body.
        SocketFitting.fit(entity, model, poseStack, buffers, light);
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void slop_testbed$body(
            LivingEntity entity,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        ReactionStage.draw(entity, model, poseStack, partialTick);
        RopeTrial.capture(entity, model, poseStack);
        Trace.body(entity, model, poseStack);
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void slop_testbed$restoreReaction(
            LivingEntity entity,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        ReactionStage.restore(entity);
        if (slop_testbed$stockStart != 0) {
            Trace.cost(System.nanoTime() - slop_testbed$stockStart);
            slop_testbed$stockStart = 0;
        }
    }
}
