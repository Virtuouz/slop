package io.github.virtuouz.slop.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.client.look.GlowingQuad;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemRenderer.class)
abstract class GlowingQuadMixin {
    /** What shines in an item is as bright at night as by day. */
    @WrapOperation(
            method = "renderQuadList",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFFII)V"))
    private void slopCore$glow(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            BakedQuad quad,
            float red,
            float green,
            float blue,
            float alpha,
            int light,
            int overlay,
            Operation<Void> draw) {
        if (!(quad instanceof GlowingQuad)) {
            draw.call(buffer, pose, quad, red, green, blue, alpha, light, overlay);
            return;
        }
        // Items are darker on the sides that face away from the light. This one faces it always.
        PoseStack.Pose lit = pose.copy();
        lit.normal()
                .rotation(
                        new Quaternionf()
                                .rotationTo(
                                        quad.getDirection().step(),
                                        RenderSystemAccessor.slopCore$lights()[0]));
        draw.call(buffer, lit, quad, red, green, blue, alpha, LightTexture.FULL_BRIGHT, overlay);
    }
}
